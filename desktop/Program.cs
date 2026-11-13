using System.Diagnostics;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace Anflix.Desktop;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();
        Application.Run(new AnflixWindow());
    }
}

internal sealed class AnflixWindow : Form
{
    private readonly WebView2 browser = new() { Dock = DockStyle.Fill };
    private const string AppHost = "appassets.anflix.local";
    private const string AppOrigin = "https://" + AppHost + "/";

    public AnflixWindow()
    {
        Text = "ANFLIX";
        MinimumSize = new Size(760, 520);
        Size = new Size(1280, 820);
        StartPosition = FormStartPosition.CenterScreen;
        BackColor = Color.FromArgb(9, 10, 15);
        Controls.Add(browser);
        Shown += async (_, _) => await StartWebViewAsync();
    }

    private async Task StartWebViewAsync()
    {
        var assets = Path.Combine(AppContext.BaseDirectory, "Assets");
        var index = Path.Combine(assets, "index.html");
        if (!File.Exists(index))
        {
            MessageBox.Show("Assets/index.html bulunamadı. EXE ile Assets klasörünü birlikte çıkar.",
                "ANFLIX", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return;
        }

        try
        {
            await browser.EnsureCoreWebView2Async();
            browser.CoreWebView2.SetVirtualHostNameToFolderMapping(
                AppHost, assets, CoreWebView2HostResourceAccessKind.DenyCors);
            browser.CoreWebView2.Settings.IsStatusBarEnabled = false;
            browser.CoreWebView2.Settings.AreDevToolsEnabled = false;
            browser.CoreWebView2.NewWindowRequested += (_, args) =>
            {
                args.Handled = true;
                OpenExternalHttps(args.Uri);
            };
            browser.CoreWebView2.NavigationStarting += (_, args) =>
            {
                if (args.Uri.StartsWith(AppOrigin, StringComparison.OrdinalIgnoreCase))
                    return;
                args.Cancel = true;
                OpenExternalHttps(args.Uri);
            };
            browser.CoreWebView2.Navigate(AppOrigin + "index.html");
        }
        catch (Exception ex)
        {
            MessageBox.Show("ANFLIX başlatılamadı. Windows WebView2 Runtime kurulumu gerekebilir.\n\n"
                            + ex.Message, "ANFLIX", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }

    private static void OpenExternalHttps(string raw)
    {
        if (!Uri.TryCreate(raw, UriKind.Absolute, out var uri) || uri.Scheme != Uri.UriSchemeHttps) return;
        try { Process.Start(new ProcessStartInfo(uri.AbsoluteUri) { UseShellExecute = true }); }
        catch { /* External link is optional. */ }
    }
}
