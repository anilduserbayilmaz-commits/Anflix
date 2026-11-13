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
            browser.CoreWebView2.WebMessageReceived += (_, args) =>
            {
                // The native website browser is opened only by our bundled local ANFLIX UI.
                if (!args.Source.StartsWith(AppOrigin, StringComparison.OrdinalIgnoreCase))
                    return;
                string text;
                try { text = args.TryGetWebMessageAsString(); }
                catch { return; }
                const string prefix = "ANFLIX_FILMMAKINESI:";
                if (text.StartsWith(prefix, StringComparison.Ordinal))
                {
                    var section = text[prefix.Length..];
                    if (section is not ("home" or "movies" or "series")) return;
                    BeginInvoke(() => new FilmMakinesiWindow(section).Show(this));
                }
                else if (text == "ANFLIX_DIZILLA:home")
                {
                    BeginInvoke(() => new FilmMakinesiWindow("home", "dizilla").Show(this));
                }
            };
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


/// <summary>
/// User-requested in-app browser. The page is remote and never receives the
/// ANFLIX local web message bridge or any video extraction capability.
/// </summary>
internal sealed class FilmMakinesiWindow : Form
{
    private const string Home = "https://filmmakinesi.to/";
    private const string Movies = "https://filmmakinesi.to/filmler-1/";
    private const string Series = "https://filmmakinesi.to/yabanci-dizi-izle-1/";
    private const string DizillaHome = "https://dizilla.la/";

    private readonly WebView2 site = new() { Dock = DockStyle.Fill };
    private readonly FlowLayoutPanel navigation = new()
    {
        Dock = DockStyle.Top,
        Height = 52,
        FlowDirection = FlowDirection.LeftToRight,
        WrapContents = false,
        AutoScroll = true,
        BackColor = Color.FromArgb(24, 18, 27)
    };
    private readonly string initial;
    private readonly string home;
    private readonly string siteName;
    private bool fullscreen;

    public FilmMakinesiWindow(string section, string siteKey = "film")
    {
        bool dizilla = siteKey == "dizilla";
        home = dizilla ? DizillaHome : Home;
        siteName = dizilla ? "Dizilla" : "FilmMakinesi";
        initial = dizilla ? DizillaHome : section == "series" ? Series : section == "movies" ? Movies : Home;
        Text = "ANFLIX · " + siteName + " (web)";
        MinimumSize = new Size(600, 420);
        Size = new Size(1180, 800);
        BackColor = Color.FromArgb(12, 11, 17);
        StartPosition = FormStartPosition.CenterParent;

        navigation.Controls.Add(Button("‹ Geri", () =>
        {
            if (site.CoreWebView2?.CanGoBack == true) site.CoreWebView2.GoBack();
            else Close();
        }));
        navigation.Controls.Add(Button("Ana sayfa", () => Navigate(home)));
        if (!dizilla)
        {
            navigation.Controls.Add(Button("Filmler", () => Navigate(Movies)));
            navigation.Controls.Add(Button("Diziler", () => Navigate(Series)));
        }
        navigation.Controls.Add(Button("↻ Yenile", () => site.CoreWebView2?.Reload()));
        navigation.Controls.Add(Button("✕ Kapat", Close));

        Controls.Add(site);
        Controls.Add(navigation);
        Shown += async (_, _) => await StartSiteAsync();
    }

    private static Button Button(string name, Action action)
    {
        var result = new Button
        {
            Text = name, Width = name.Length > 8 ? 115 : 88,
            Height = 38, FlatStyle = FlatStyle.Flat,
            ForeColor = Color.White, BackColor = Color.FromArgb(52, 38, 50),
            Margin = new Padding(4, 6, 4, 4)
        };
        result.FlatAppearance.BorderSize = 0;
        result.Click += (_, _) => action();
        return result;
    }

    private void Navigate(string url)
    {
        if (site.CoreWebView2 != null) site.CoreWebView2.Navigate(url);
    }

    private async Task StartSiteAsync()
    {
        try
        {
            await site.EnsureCoreWebView2Async();
            site.CoreWebView2.Settings.AreDevToolsEnabled = false;
            site.CoreWebView2.Settings.IsStatusBarEnabled = false;
            site.CoreWebView2.Settings.IsWebMessageEnabled = false;
            site.CoreWebView2.Settings.IsScriptEnabled = true;
            site.CoreWebView2.NewWindowRequested += (_, args) =>
            {
                // The remote site cannot open popup or advertising windows.
                args.Handled = true;
            };
            site.CoreWebView2.NavigationStarting += (_, args) =>
            {
                if (!Uri.TryCreate(args.Uri, UriKind.Absolute, out var target) ||
                    target.Scheme != Uri.UriSchemeHttps)
                {
                    args.Cancel = true;
                }
            };
            site.CoreWebView2.ContainsFullScreenElementChanged += (_, _) =>
            {
                bool shouldFullscreen = site.CoreWebView2.ContainsFullScreenElement;
                if (shouldFullscreen == fullscreen) return;
                fullscreen = shouldFullscreen;
                navigation.Visible = !fullscreen;
                FormBorderStyle = fullscreen ? FormBorderStyle.None : FormBorderStyle.Sizable;
                WindowState = fullscreen ? FormWindowState.Maximized : FormWindowState.Normal;
            };
            site.CoreWebView2.Navigate(initial);
        }
        catch (Exception ex)
        {
            MessageBox.Show(this, siteName + " WebView2 içinde başlatılamadı.\n\n" + ex.Message,
                "ANFLIX", MessageBoxButtons.OK, MessageBoxIcon.Warning);
        }
    }
}
