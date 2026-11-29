using Atril.Core.Protocol;

namespace Atril.Core.Status;

public enum TrayState
{
    Problem,
    WaitingPowerPoint,
    Ready,
    Preparing,
    ShowRunning,
}

public enum NetworkProblem
{
    PublicNetwork,
    FirewallMissing,
    PortInUse,
    NoNetwork,
}

public sealed record HostStatus(
    TrayState State,
    NetworkProblem? Problem,
    int Devices,
    int? Position,
    int? Total,
    int ImagesReady,
    int SlideCount,
    string? PresentationTitle,
    bool PowerPointHidden)
{
    public int MissingImages => Math.Max(0, SlideCount - ImagesReady);

    public static HostStatus Evaluate(StateSnapshot snapshot, int devices, NetworkProblem? problem, bool powerPointHidden)
    {
        ArgumentNullException.ThrowIfNull(snapshot);
        var presentation = snapshot.Presentation;
        var show = snapshot.Show is { Status: not ShowStatus.Ended } running ? running : null;
        var state = problem switch
        {
            not null => TrayState.Problem,
            _ when snapshot.PowerPoint == PowerPointStatus.NotRunning => TrayState.WaitingPowerPoint,
            _ when show is not null => TrayState.ShowRunning,
            _ when presentation is not null && presentation.ImagesReady < presentation.SlideCount => TrayState.Preparing,
            _ => TrayState.Ready,
        };
        return new HostStatus(
            state,
            problem,
            devices,
            show?.Position,
            show?.Total,
            presentation?.ImagesReady ?? 0,
            presentation?.SlideCount ?? 0,
            presentation?.Title,
            powerPointHidden && snapshot.PowerPoint == PowerPointStatus.NotRunning);
    }
}
