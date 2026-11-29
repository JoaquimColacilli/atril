using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.Versioning;
using Atril.Core.Live;
using Microsoft.Extensions.Logging;
using Windows.Win32;
using Windows.Win32.Foundation;
using Windows.Win32.Graphics.Gdi;
using Windows.Win32.UI.HiDpi;

namespace Atril.App.Platform;

internal sealed partial class ScreenGrabber(ILogger<ScreenGrabber> logger) : IScreenGrabber
{
    private const nint PerMonitorAwareV2 = -4;

    private int _reported;

    public string ContentType => LiveCaptures.Jpeg;

    public unsafe IScreenFrame? Grab(ScreenTarget target)
    {
        ArgumentNullException.ThrowIfNull(target);
        if (target.Width <= 0 || target.Height <= 0)
        {
            return null;
        }

        var started = Stopwatch.GetTimestamp();
        var previous = default(DPI_AWARENESS_CONTEXT);
        if (PerMonitorSupported)
        {
            previous = PInvoke.SetThreadDpiAwarenessContext((DPI_AWARENESS_CONTEXT)(void*)PerMonitorAwareV2);
        }

        var screen = PInvoke.GetDC(HWND.Null);
        var memory = PInvoke.CreateCompatibleDC(screen);
        try
        {
            var info = default(BITMAPINFO);
            info.bmiHeader.biSize = (uint)sizeof(BITMAPINFOHEADER);
            info.bmiHeader.biWidth = target.Width;
            info.bmiHeader.biHeight = -target.Height;
            info.bmiHeader.biPlanes = 1;
            info.bmiHeader.biBitCount = 32;
            void* bits;
            var bitmap = PInvoke.CreateDIBSection(memory, &info, DIB_USAGE.DIB_RGB_COLORS, &bits, HANDLE.Null, 0);
            if (bitmap.IsNull)
            {
                Report(false, "CreateDIBSection failed", target, 0);
                return null;
            }

            var selected = PInvoke.SelectObject(memory, bitmap);
            var copied = PInvoke.BitBlt(memory, 0, 0, target.Width, target.Height, screen, target.Left, target.Top, ROP_CODE.SRCCOPY | ROP_CODE.CAPTUREBLT);
            PInvoke.SelectObject(memory, selected);
            if (!copied)
            {
                PInvoke.DeleteObject(bitmap);
                Report(false, "BitBlt failed", target, 0);
                return null;
            }

            var frame = new Frame(bitmap, (nint)bits, target.Width, target.Height);
            Report(!frame.Blank, frame.Blank ? "the capture is black" : "ok", target, (long)Stopwatch.GetElapsedTime(started).TotalMilliseconds);
            return frame;
        }
        finally
        {
            PInvoke.DeleteDC(memory);
            _ = PInvoke.ReleaseDC(HWND.Null, screen);
            if (PerMonitorSupported && !previous.IsNull)
            {
                PInvoke.SetThreadDpiAwarenessContext(previous);
            }
        }
    }

    [SupportedOSPlatformGuard("windows10.0.14393")]
    private static bool PerMonitorSupported => OperatingSystem.IsWindowsVersionAtLeast(10, 0, 14393);

    private void Report(bool ok, string result, ScreenTarget target, long elapsedMilliseconds)
    {
        var flag = ok ? 1 : 2;
        if ((Interlocked.Or(ref _reported, flag) & flag) != 0)
        {
            return;
        }

        if (ok)
        {
            CaptureFirst(logger, target.Width, target.Height, target.Left, target.Top, elapsedMilliseconds);
        }
        else
        {
            CaptureFailed(logger, result, target.Width, target.Height);
        }
    }

    [LoggerMessage(EventId = 300, Level = LogLevel.Information, Message = "First screen capture of the show window: {Width}x{Height} at ({Left}, {Top}) in {ElapsedMs} ms")]
    private static partial void CaptureFirst(ILogger logger, int width, int height, int left, int top, long elapsedMs);

    [LoggerMessage(EventId = 301, Level = LogLevel.Warning, Message = "Screen capture of the show window failed: {Result} ({Width}x{Height}); the tablet shows no live view")]
    private static partial void CaptureFailed(ILogger logger, string result, int width, int height);

    private sealed class Frame : IScreenFrame
    {
        private const int Columns = 64;
        private const int Rows = 36;
        private const int MaxWidth = 1600;
        private const long Quality = 85;
        private const int BlackLevel = 6;
        private static readonly ImageCodecInfo JpegCodec = ImageCodecInfo.GetImageEncoders().First(codec => codec.FormatID == ImageFormat.Jpeg.Guid);

        private readonly HBITMAP _bitmap;
        private readonly nint _bits;
        private readonly int _width;
        private readonly int _height;
        private bool _disposed;

        public Frame(HBITMAP bitmap, nint bits, int width, int height)
        {
            _bitmap = bitmap;
            _bits = bits;
            _width = width;
            _height = height;
            (Fingerprint, Blank) = Reduce();
        }

        public ulong Fingerprint { get; }

        public bool Blank { get; }

        public byte[]? Encode()
        {
            ObjectDisposedException.ThrowIf(_disposed, this);
            using var source = new Bitmap(_width, _height, _width * 4, PixelFormat.Format32bppRgb, _bits);
            using var parameters = new EncoderParameters(1);
            parameters.Param[0] = new EncoderParameter(Encoder.Quality, Quality);
            using var stream = new MemoryStream();
            if (_width <= MaxWidth)
            {
                source.Save(stream, JpegCodec, parameters);
                return stream.ToArray();
            }

            var height = (int)Math.Round((double)_height * MaxWidth / _width);
            using var scaled = new Bitmap(MaxWidth, height, PixelFormat.Format24bppRgb);
            using (var graphics = Graphics.FromImage(scaled))
            {
                graphics.InterpolationMode = InterpolationMode.HighQualityBicubic;
                graphics.DrawImage(source, 0, 0, MaxWidth, height);
            }

            scaled.Save(stream, JpegCodec, parameters);
            return stream.ToArray();
        }

        public void Dispose()
        {
            if (!_disposed)
            {
                _disposed = true;
                PInvoke.DeleteObject(_bitmap);
            }
        }

        private unsafe (ulong Fingerprint, bool Blank) Reduce()
        {
            var sums = new long[Columns * Rows * 3];
            var counts = new int[Columns * Rows];
            var column = new int[_width];
            for (var x = 0; x < _width; x++)
            {
                column[x] = x * Columns / _width;
            }

            var pixels = (byte*)_bits;
            for (var y = 0; y < _height; y++)
            {
                var row = y * Rows / _height * Columns;
                var line = pixels + ((long)y * _width * 4);
                for (var x = 0; x < _width; x++)
                {
                    var cell = row + column[x];
                    var pixel = line + (x * 4);
                    sums[cell * 3] += pixel[0];
                    sums[(cell * 3) + 1] += pixel[1];
                    sums[(cell * 3) + 2] += pixel[2];
                    counts[cell]++;
                }
            }

            var hash = 14695981039346656037UL;
            var blank = true;
            for (var cell = 0; cell < counts.Length; cell++)
            {
                var count = Math.Max(1, counts[cell]);
                for (var channel = 0; channel < 3; channel++)
                {
                    var average = sums[(cell * 3) + channel] / count;
                    blank &= average <= BlackLevel;
                    hash = (hash ^ (ulong)(average >> 2)) * 1099511628211UL;
                }
            }

            return (hash, blank);
        }
    }
}
