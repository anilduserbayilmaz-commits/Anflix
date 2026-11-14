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
        Application.Run(new FilmMakinesiWindow());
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
    private static readonly string[] Home =
    {
        "https://dizilla.la/",
        "https://filmmakinesi.to/",
        "https://liveball.sx/league/tr-superleague",
        "https://tur.sportplus.tv/football/"
    };
    private static readonly string[] Titles = { "Dizilla", "FilmMakinesi", "LiveBall Süper Lig", "SportPlus Futbol" };
    private const string FilmMovies = "https://filmmakinesi.to/filmler-1/";
    private const string FilmSeries = "https://filmmakinesi.to/yabanci-dizi-izle-1/";

    private readonly TabControl tabs = new()
    {
        Dock = DockStyle.Fill,
        Font = new Font("Segoe UI", 12, FontStyle.Bold)
    };
    private readonly WebView2[] views = { new() { Dock = DockStyle.Fill }, new() { Dock = DockStyle.Fill }, new() { Dock = DockStyle.Fill }, new() { Dock = DockStyle.Fill } };
    private readonly FlowLayoutPanel header = new()
    {
        Dock = DockStyle.Top,
        Height = 54,
        FlowDirection = FlowDirection.LeftToRight,
        WrapContents = false,
        AutoScroll = true,
        BackColor = Color.FromArgb(24, 18, 27)
    };
    private readonly string[] initial = (string[])Home.Clone();
    private bool fullscreen;

    public FilmMakinesiWindow(string section = "home", string siteKey = "dizilla")
    {
        var preferred = siteKey == "film" ? 1 : siteKey == "liveball" ? 2 : siteKey == "sportplus" ? 3 : 0;
        if (preferred == 1)
            initial[1] = section == "series" ? FilmSeries : section == "movies" ? FilmMovies : Home[1];

        Text = "ANFLIX · Dizilla / FilmMakinesi / LiveBall / SportPlus";
        MinimumSize = new Size(600, 420);
        Size = new Size(1240, 820);
        BackColor = Color.FromArgb(12, 11, 17);
        StartPosition = FormStartPosition.CenterScreen;

        var brand = new Label
        {
            Text = "AN", AccessibleName = "ANFLIX", Font = new Font("Segoe UI", 21, FontStyle.Bold),
            Width = 72, Height = 42, ForeColor = Color.FromArgb(237, 51, 74),
            TextAlign = ContentAlignment.MiddleCenter, Margin = new Padding(4, 4, 4, 0)
        };
        header.Controls.Add(brand);
        header.Controls.Add(Button("‹ Geri", Back));
        header.Controls.Add(Button("↻ Yenile", Reload));
        header.Controls.Add(Button("✕ Çık", Close));

        for (int i = 0; i < views.Length; i++)
        {
            var page = new TabPage(Titles[i]) { BackColor = Color.FromArgb(10, 10, 15) };
            page.Controls.Add(views[i]);
            tabs.TabPages.Add(page);
        }
        Controls.Add(tabs);
        Controls.Add(header);
        tabs.SelectedIndex = preferred;
        tabs.SelectedIndexChanged += async (_, _) => await EnsureTabAsync(tabs.SelectedIndex);
        Shown += async (_, _) => await EnsureTabAsync(tabs.SelectedIndex);
    }

    private static Button Button(string title, Action callback)
    {
        var button = new Button
        {
            Text = title, Width = 104, Height = 40,
            Margin = new Padding(4, 6, 4, 4),
            FlatStyle = FlatStyle.Flat,
            BackColor = Color.FromArgb(52, 38, 50),
            ForeColor = Color.White
        };
        button.FlatAppearance.BorderSize = 0;
        button.Click += (_, _) => callback();
        return button;
    }

    private WebView2 Active => views[Math.Max(0, tabs.SelectedIndex)];

    private void Back()
    {
        if (fullscreen) { LeaveFullscreen(); return; }
        if (Active.CoreWebView2?.CanGoBack == true) Active.CoreWebView2.GoBack();
        else Close();
    }
    private void Reload()
    {
        if (tabs.SelectedIndex == 2) liveBallRetry?.Stop();
        Active.CoreWebView2?.Reload();
    }

    private System.Windows.Forms.Timer? liveBallRetry;

    private void ArmLiveBallRetry(CoreWebView2 web)
    {
        var timer = new System.Windows.Forms.Timer { Interval = 10_000 };
        liveBallRetry = timer;
        ulong? firstNavigation = null;
        web.NavigationStarting += (_, args) =>
        {
            if (firstNavigation is null) firstNavigation = args.NavigationId;
            else if (firstNavigation != args.NavigationId) timer.Stop();
        };
        web.NavigationCompleted += (_, args) =>
        {
            if (args.NavigationId == firstNavigation && args.IsSuccess) timer.Stop();
        };
        tabs.SelectedIndexChanged += (_, _) =>
        {
            if (tabs.SelectedIndex != 2) timer.Stop();
        };
        timer.Tick += (_, _) =>
        {
            timer.Stop();
            if (tabs.SelectedIndex == 2 && !IsDisposed)
                web.Reload();
        };
        Disposed += (_, _) => timer.Dispose();
        timer.Start();
    }

    private void LeaveFullscreen()
    {
        fullscreen = false;
        header.Visible = true;
        tabs.Appearance = TabAppearance.Normal;
        FormBorderStyle = FormBorderStyle.Sizable;
        WindowState = FormWindowState.Normal;
    }

    private async Task EnsureTabAsync(int index)
    {
        if (index < 0 || index >= views.Length) return;
        var view = views[index];
        if (view.CoreWebView2 != null) return;
        try
        {
            await view.EnsureCoreWebView2Async();
            var web = view.CoreWebView2;
            web.Settings.AreDevToolsEnabled = false;
            web.Settings.IsStatusBarEnabled = false;
            web.Settings.IsWebMessageEnabled = false;
            web.Settings.IsScriptEnabled = true;
            web.NewWindowRequested += (_, args) => { args.Handled = true; };
            web.NavigationStarting += (_, args) =>
            {
                if (!Uri.TryCreate(args.Uri, UriKind.Absolute, out var uri) ||
                    uri.Scheme != Uri.UriSchemeHttps)
                    args.Cancel = true;
            };
            web.ContainsFullScreenElementChanged += (_, _) =>
            {
                if (tabs.SelectedIndex != index) return;
                if (web.ContainsFullScreenElement)
                {
                    fullscreen = true;
                    header.Visible = false;
                    tabs.Appearance = TabAppearance.FlatButtons;
                    FormBorderStyle = FormBorderStyle.None;
                    WindowState = FormWindowState.Maximized;
                }
                else if (fullscreen) LeaveFullscreen();
            };
            if (index == 2) ArmLiveBallRetry(web);
            web.Navigate(initial[index]);
        }
        catch (Exception e)
        {
            MessageBox.Show(this, Titles[index] + " açılırken sorun oluştu:\n\n" + e.Message,
                "ANFLIX", MessageBoxButtons.OK, MessageBoxIcon.Warning);
        }
    }
}
