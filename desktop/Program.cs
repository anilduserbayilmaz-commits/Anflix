using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;
using System;
using System.IO;
using System.Drawing;
using System.Windows.Forms;

namespace Anflix.Desktop;

internal static class Program {
  [STAThread]
  private static void Main() {
    ApplicationConfiguration.Initialize();
    Application.Run(new AnflixWindow());
  }
}

internal sealed class AnflixWindow : Form {
  private readonly WebView2 browser = new() { Dock = DockStyle.Fill };
  public AnflixWindow() {
    Text = "ANFLIX";
    Width = 1280;
    Height = 800;
    MinimumSize = new Size(440, 570);
    BackColor = Color.FromArgb(10,11,17);
    Controls.Add(browser);
    Shown += Initialize;
  }

  private async void Initialize(object? sender, EventArgs e) {
    try {
      string assets = Path.Combine(AppContext.BaseDirectory, "assets");
      string page = Path.Combine(assets, "index.html");
      if (!File.Exists(page)) throw new FileNotFoundException("ANFLIX arayüz dosyası bulunamadı.",page);
      await browser.EnsureCoreWebView2Async();
      browser.CoreWebView2.Settings.AreDevToolsEnabled = false;
      browser.CoreWebView2.Settings.AreDefaultContextMenusEnabled = false;
      browser.CoreWebView2.Settings.IsStatusBarEnabled = false;
      browser.CoreWebView2.SetVirtualHostNameToFolderMapping(
        "anflix.internal", assets, CoreWebView2HostResourceAccessKind.DenyCors);
      browser.CoreWebView2.Navigate("https://anflix.internal/index.html");
    } catch (Exception ex) {
      MessageBox.Show(this,
        "ANFLIX başlatılamadı. Microsoft Edge WebView2 Runtime kurulu olmalı.\n\n" + ex.Message,
        "ANFLIX",MessageBoxButtons.OK, MessageBoxIcon.Error);
    }
  }
}
