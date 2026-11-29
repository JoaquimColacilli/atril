using Atril.Core.Live;

namespace Atril.Core.Tests.Live;

public sealed class CaptureScheduleTests
{
    private const ulong Partial = 1;
    private const ulong Complete = 2;
    private const ulong Other = 3;

    private readonly CaptureSchedule _schedule = new(CaptureTimings.Default);

    [Fact]
    public void NothingIsDueBeforeATrigger()
    {
        _schedule.NextDue.ShouldBeNull();
        _schedule.Next(Ms(10_000)).ShouldBe(CaptureStep.Wait);
    }

    [Fact]
    public void TheFirstCaptureIsDueAfter150Milliseconds()
    {
        _schedule.Trigger(Ms(0));

        _schedule.NextDue.ShouldBe(Ms(150));
        _schedule.Next(Ms(149)).ShouldBe(CaptureStep.Wait);
        _schedule.Next(Ms(150)).ShouldBe(CaptureStep.Capture);
    }

    [Fact]
    public void TheFirstFramePublishesTheHeldChange()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Next(Ms(150)).ShouldBe(CaptureStep.Capture);

        _schedule.Frame(_schedule.Generation, Ms(160), Partial).ShouldBe(FrameDecision.PublishFirst);

        _schedule.Pending.ShouldBeFalse();
        _schedule.NextDue.ShouldBe(Ms(280));
    }

    [Fact]
    public void TwoEqualFramesInARowPublishTheFinalOne()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Frame(_schedule.Generation, Ms(150), Partial).ShouldBe(FrameDecision.PublishFirst);
        _schedule.Frame(_schedule.Generation, Ms(270), Complete).ShouldBe(FrameDecision.Continue);

        _schedule.Frame(_schedule.Generation, Ms(390), Complete).ShouldBe(FrameDecision.PublishFinal);

        _schedule.NextDue.ShouldBeNull();
    }

    [Fact]
    public void AFirstFrameThatIsAlreadyStillNeedsNoSecondPublish()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Frame(_schedule.Generation, Ms(150), Complete).ShouldBe(FrameDecision.PublishFirst);

        _schedule.Frame(_schedule.Generation, Ms(270), Complete).ShouldBe(FrameDecision.Settled);

        _schedule.NextDue.ShouldBeNull();
    }

    [Fact]
    public void AnimationsThatNeverSettleStopAtFourSeconds()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Frame(_schedule.Generation, Ms(150), Partial).ShouldBe(FrameDecision.PublishFirst);
        _schedule.Frame(_schedule.Generation, Ms(3_990), Other).ShouldBe(FrameDecision.Continue);

        _schedule.Frame(_schedule.Generation, Ms(4_000), Complete).ShouldBe(FrameDecision.PublishFinal);

        _schedule.NextDue.ShouldBeNull();
    }

    [Fact]
    public void WithoutACaptureTheChangeGoesOutAt300Milliseconds()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Next(Ms(150)).ShouldBe(CaptureStep.Capture);
        _schedule.Failed(_schedule.Generation, Ms(160));
        _schedule.NextDue.ShouldBe(Ms(280));
        _schedule.Next(Ms(280)).ShouldBe(CaptureStep.Capture);
        _schedule.Failed(_schedule.Generation, Ms(290));

        _schedule.Next(Ms(300)).ShouldBe(CaptureStep.PublishWithoutScreen);

        _schedule.Pending.ShouldBeFalse();
    }

    [Fact]
    public void ALaterFrameStillPublishesAfterTheFallback()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Failed(_schedule.Generation, Ms(150));
        _schedule.Next(Ms(270)).ShouldBe(CaptureStep.Capture);
        _schedule.Failed(_schedule.Generation, Ms(290));
        _schedule.Next(Ms(300)).ShouldBe(CaptureStep.PublishWithoutScreen);

        _schedule.Frame(_schedule.Generation, Ms(410), Partial).ShouldBe(FrameDecision.PublishFirst);
    }

    [Fact]
    public void ANewTriggerCancelsTheRunningSequence()
    {
        _schedule.Trigger(Ms(0));
        var cancelled = _schedule.Generation;
        _schedule.Next(Ms(150)).ShouldBe(CaptureStep.Capture);

        _schedule.Trigger(Ms(200));

        _schedule.Frame(cancelled, Ms(210), Partial).ShouldBe(FrameDecision.Stale);
        _schedule.NextDue.ShouldBe(Ms(300));
        _schedule.Next(Ms(300)).ShouldBe(CaptureStep.PublishWithoutScreen);
        _schedule.Next(Ms(350)).ShouldBe(CaptureStep.Capture);
        _schedule.Frame(_schedule.Generation, Ms(360), Partial).ShouldBe(FrameDecision.PublishFirst);
    }

    [Fact]
    public void QuickTriggersKeepTheFirstDeadline()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Trigger(Ms(100));
        _schedule.Trigger(Ms(200));

        _schedule.Next(Ms(300)).ShouldBe(CaptureStep.PublishWithoutScreen);
    }

    [Fact]
    public void StopCancelsEverything()
    {
        _schedule.Trigger(Ms(0));
        var stopped = _schedule.Generation;

        _schedule.Stop();

        _schedule.NextDue.ShouldBeNull();
        _schedule.Pending.ShouldBeFalse();
        _schedule.Frame(stopped, Ms(150), Partial).ShouldBe(FrameDecision.Stale);
    }

    [Fact]
    public void CapturesThatKeepFailingGiveUpAtFourSeconds()
    {
        _schedule.Trigger(Ms(0));
        _schedule.Next(Ms(300)).ShouldBe(CaptureStep.Capture);
        _schedule.Failed(_schedule.Generation, Ms(4_000));

        _schedule.Next(Ms(4_000)).ShouldBe(CaptureStep.PublishWithoutScreen);
        _schedule.NextDue.ShouldBeNull();
    }

    private static TimeSpan Ms(int milliseconds) => TimeSpan.FromMilliseconds(milliseconds);
}
