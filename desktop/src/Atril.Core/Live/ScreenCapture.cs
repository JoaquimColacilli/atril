using Atril.Core.Protocol;
using Atril.Core.State;

namespace Atril.Core.Live;

public sealed record ScreenTarget(nint Window, int Left, int Top, int Width, int Height);

public interface IScreenFrame : IDisposable
{
    ulong Fingerprint { get; }

    bool Blank { get; }

    byte[]? Encode();
}

public interface IScreenGrabber
{
    string ContentType { get; }

    IScreenFrame? Grab(ScreenTarget target);
}

public sealed record ScreenKey(string PresentationId, int Index, int? ClicksDone, ShowStatus Status)
{
    public bool Capturable => Status is ShowStatus.Running or ShowStatus.Paused;

    public static ScreenKey? Of(HostContent content)
    {
        ArgumentNullException.ThrowIfNull(content);
        return content.Presentation is { } presentation && content.Show is { } show
            ? new ScreenKey(presentation.Id, show.Current.Index, show.Current.Clicks?.Done, show.Status)
            : null;
    }
}
