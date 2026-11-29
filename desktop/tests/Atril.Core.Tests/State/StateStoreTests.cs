using Atril.Core.Protocol;
using Atril.Core.State;
using Microsoft.Extensions.Time.Testing;

namespace Atril.Core.Tests.State;

public sealed class StateStoreTests
{
    private static readonly HostInfo Host = new("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", "0.1.0");

    private readonly FakeTimeProvider _time = new(new DateTimeOffset(2026, 11, 29, 18, 30, 0, TimeSpan.Zero));

    [Fact]
    public void StartsWithPowerPointNotRunningAtRevisionOne()
    {
        using var store = new StateStore(Host, _time);

        store.Current.Revision.ShouldBe(1);
        store.Current.PowerPoint.ShouldBe(PowerPointStatus.NotRunning);
        store.Current.Presentation.ShouldBeNull();
        store.Current.Show.ShouldBeNull();
        store.Current.Host.ShouldBe(Host);
    }

    [Fact]
    public void RevisionGrowsByOnePerPublishedSnapshot()
    {
        using var store = new StateStore(Host, _time);

        store.Update(Waiting("A"));
        _time.Advance(TimeSpan.FromMilliseconds(31));
        store.Update(Waiting("B"));

        store.Current.Revision.ShouldBe(3);
        store.Current.Presentation!.Title.ShouldBe("B");
    }

    [Fact]
    public void ContentEqualToTheCurrentIsNotPublished()
    {
        using var store = new StateStore(Host, _time);
        var published = new List<StateSnapshot>();
        using var subscription = store.Subscribe(published.Add);

        store.Update(Waiting("A"));
        _time.Advance(TimeSpan.FromMilliseconds(31));
        store.Update(Waiting("A"));
        _time.Advance(TimeSpan.FromMilliseconds(31));

        published.Count.ShouldBe(1);
        store.Current.Revision.ShouldBe(2);
    }

    [Fact]
    public void BurstOfChangesPublishesAtMostTwoSnapshotsEndingInTheLast()
    {
        using var store = new StateStore(Host, _time);
        var published = new List<StateSnapshot>();
        using var subscription = store.Subscribe(published.Add);

        for (var i = 0; i < 10; i++)
        {
            store.Update(Waiting($"T{i}"));
            _time.Advance(TimeSpan.FromMilliseconds(1));
        }

        _time.Advance(TimeSpan.FromMilliseconds(50));

        published.Count.ShouldBeLessThanOrEqualTo(2);
        store.Current.Presentation!.Title.ShouldBe("T9");
        published[^1].ShouldBe(store.Current);
    }

    [Fact]
    public void HostTimeIsStampedWhenPublished()
    {
        using var store = new StateStore(Host, _time);
        _time.Advance(TimeSpan.FromSeconds(5));
        var expected = _time.GetUtcNow();

        store.Update(Waiting("A"));

        store.Current.HostTime.ShouldBe(expected);
    }

    [Fact]
    public void DisposedSubscriptionStopsReceiving()
    {
        using var store = new StateStore(Host, _time);
        var published = new List<StateSnapshot>();
        var subscription = store.Subscribe(published.Add);

        subscription.Dispose();
        store.Update(Waiting("A"));

        published.ShouldBeEmpty();
    }

    private static HostContent Waiting(string title) =>
        new(PowerPointStatus.Connected, new PresentationInfo("p_8f2a6c1d9e4b7a30", title, 24, 1.7778, 0), null);
}
