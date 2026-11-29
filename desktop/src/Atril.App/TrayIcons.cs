using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using Atril.Core.Status;
using Microsoft.Win32;
using Windows.Win32;
using Windows.Win32.UI.WindowsAndMessaging;

namespace Atril.App;

internal static class TrayIcons
{
    private static readonly Color Ink = Color.FromArgb(0x18, 0x18, 0x1B);
    private static readonly Color Paper = Color.FromArgb(0xF4, 0xF4, 0xF5);
    private static readonly Color DimOnDark = Color.FromArgb(0xA1, 0xA1, 0xAA);
    private static readonly Color DimOnLight = Color.FromArgb(0x71, 0x71, 0x7A);
    private static readonly Color Live = Color.FromArgb(0x34, 0xD3, 0x99);
    private static readonly Color Warning = Color.FromArgb(0xFB, 0xBF, 0x24);
    private static readonly Color Danger = Color.FromArgb(0xEF, 0x44, 0x44);

    public static bool LightTaskbar()
    {
        using var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
        return key?.GetValue("SystemUsesLightTheme") is int light && light != 0;
    }

    public static Icon Create(TrayState state, int size, bool lightTaskbar)
    {
        using var bitmap = new Bitmap(size, size, PixelFormat.Format32bppArgb);
        using (var graphics = Graphics.FromImage(bitmap))
        {
            graphics.SmoothingMode = SmoothingMode.AntiAlias;
            graphics.PixelOffsetMode = PixelOffsetMode.HighQuality;
            graphics.Clear(Color.Transparent);
            var glyph = state == TrayState.WaitingPowerPoint ? (lightTaskbar ? DimOnLight : DimOnDark) : (lightTaskbar ? Ink : Paper);
            DrawGlyph(graphics, size, glyph);
            Color? badge = state switch
            {
                TrayState.ShowRunning => Live,
                TrayState.Preparing => Warning,
                TrayState.Problem => Danger,
                _ => null,
            };
            if (badge is { } color)
            {
                DrawBadge(graphics, size, color, exclamation: state == TrayState.Problem, lightTaskbar);
            }
        }

        var handle = bitmap.GetHicon();
        try
        {
            using var borrowed = Icon.FromHandle(handle);
            return (Icon)borrowed.Clone();
        }
        finally
        {
            PInvoke.DestroyIcon(new HICON(handle));
        }
    }

    public static void DrawGlyph(Graphics graphics, float size, Color color)
    {
        ArgumentNullException.ThrowIfNull(graphics);
        var scale = size / 48f;
        using var brush = new SolidBrush(color);
        graphics.FillPolygon(brush, [Point(1, 10, scale), Point(45, 2, scale), Point(47, 11, scale), Point(3, 19, scale)]);
        graphics.FillRectangle(brush, 21.5f * scale, 16 * scale, 6 * scale, 25 * scale);
        using var foot = Rounded(8 * scale, 40 * scale, 33 * scale, 6 * scale, 2 * scale);
        graphics.FillPath(brush, foot);
    }

    private static void DrawBadge(Graphics graphics, int size, Color color, bool exclamation, bool lightTaskbar)
    {
        var diameter = size * 0.5f;
        var x = size - diameter;
        var y = size - diameter;
        using (var ring = new SolidBrush(lightTaskbar ? Color.White : Color.Black))
        {
            var ringWidth = Math.Max(1f, size / 16f);
            graphics.FillEllipse(ring, x - ringWidth, y - ringWidth, diameter + ringWidth * 2, diameter + ringWidth * 2);
        }

        using var fill = new SolidBrush(color);
        graphics.FillEllipse(fill, x, y, diameter, diameter);
        if (!exclamation)
        {
            return;
        }

        using var mark = new SolidBrush(Color.White);
        var stroke = diameter * 0.18f;
        var center = x + diameter / 2;
        graphics.FillRectangle(mark, center - stroke / 2, y + diameter * 0.2f, stroke, diameter * 0.38f);
        graphics.FillRectangle(mark, center - stroke / 2, y + diameter * 0.66f, stroke, stroke);
    }

    private static PointF Point(float x, float y, float scale) => new(x * scale, y * scale);

    private static GraphicsPath Rounded(float x, float y, float width, float height, float radius)
    {
        var path = new GraphicsPath();
        var diameter = radius * 2;
        path.AddArc(x, y, diameter, diameter, 180, 90);
        path.AddArc(x + width - diameter, y, diameter, diameter, 270, 90);
        path.AddArc(x + width - diameter, y + height - diameter, diameter, diameter, 0, 90);
        path.AddArc(x, y + height - diameter, diameter, diameter, 90, 90);
        path.CloseFigure();
        return path;
    }
}
