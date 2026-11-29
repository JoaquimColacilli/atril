using System.Text.Json;
using Atril.Core.Protocol;
using Atril.Core.Status;

namespace Atril.Core.Tests.Status;

public sealed class HostStatusTests
{
    [Fact]
    public void ANetworkProblemWinsOverARunningShow()
    {
        var status = HostStatus.Evaluate(Fixture("state-running.json"), devices: 2, NetworkProblem.FirewallMissing, powerPointHidden: false);

        status.State.ShouldBe(TrayState.Problem);
        status.Problem.ShouldBe(NetworkProblem.FirewallMissing);
    }

    [Fact]
    public void WithoutPowerPointItWaits()
    {
        var status = HostStatus.Evaluate(Fixture("state-powerpoint-not-running.json"), devices: 1, problem: null, powerPointHidden: true);

        status.State.ShouldBe(TrayState.WaitingPowerPoint);
        status.PowerPointHidden.ShouldBeTrue();
    }

    [Fact]
    public void ARunningShowReportsItsPositionAndDevices()
    {
        var status = HostStatus.Evaluate(Fixture("state-running.json"), devices: 2, problem: null, powerPointHidden: false);

        status.State.ShouldBe(TrayState.ShowRunning);
        status.Position.ShouldBe(6);
        status.Total.ShouldBe(23);
        status.Devices.ShouldBe(2);
        status.MissingImages.ShouldBe(0);
    }

    [Fact]
    public void APresentationStillExportingIsPreparing()
    {
        var status = HostStatus.Evaluate(Fixture("state-waiting-show.json"), devices: 0, problem: null, powerPointHidden: false);

        status.State.ShouldBe(TrayState.Preparing);
        status.ImagesReady.ShouldBe(12);
        status.SlideCount.ShouldBe(24);
        status.MissingImages.ShouldBe(12);
    }

    [Fact]
    public void AnEndedShowWithEveryImageIsReady()
    {
        var status = HostStatus.Evaluate(Fixture("state-ended.json"), devices: 1, problem: null, powerPointHidden: false);

        status.State.ShouldBe(TrayState.Ready);
    }

    [Fact]
    public void AShowWithMissingImagesStillShowsTheSlide()
    {
        var running = Fixture("state-running.json");
        var snapshot = running with { Presentation = running.Presentation! with { ImagesReady = 20 } };

        var status = HostStatus.Evaluate(snapshot, devices: 1, problem: null, powerPointHidden: false);

        status.State.ShouldBe(TrayState.ShowRunning);
        status.MissingImages.ShouldBe(4);
    }

    private static StateSnapshot Fixture(string name)
    {
        var json = File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "fixtures", name));
        return JsonSerializer.Deserialize(json, AtrilJsonContext.Default.StateSnapshot)!;
    }
}
