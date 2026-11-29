using Atril.Core.Live;

namespace Atril.Core.Tests.Live;

public sealed class LiveCapturesTests
{
    [Fact]
    public void ACaptureIsFoundByItsIdAndServedUnderLive()
    {
        var captures = new LiveCaptures();

        var capture = captures.Add([1, 2, 3], LiveCaptures.Jpeg);

        capture.Id.ShouldMatch("^c_[a-f0-9]{16}$");
        capture.Path.ShouldBe($"/v1/live/{capture.Id}.jpg");
        captures.TryGet(capture.Id, out var found).ShouldBeTrue();
        found!.Bytes.ToArray().ShouldBe(new byte[] { 1, 2, 3 });
        found.ContentType.ShouldBe("image/jpeg");
    }

    [Fact]
    public void EveryCaptureGetsANewId()
    {
        var captures = new LiveCaptures();

        var first = captures.Add([1], LiveCaptures.Jpeg);
        var second = captures.Add([1], LiveCaptures.Jpeg);

        second.Id.ShouldNotBe(first.Id);
    }

    [Fact]
    public void OnlyTheLastTenAreKept()
    {
        var captures = new LiveCaptures();

        var ids = Enumerable.Range(0, LiveCaptures.Kept + 1).Select(index => captures.Add([(byte)index], LiveCaptures.Jpeg).Id).ToArray();

        captures.TryGet(ids[0], out _).ShouldBeFalse();
        foreach (var id in ids.Skip(1))
        {
            captures.TryGet(id, out _).ShouldBeTrue(id);
        }
    }

    [Theory]
    [InlineData("")]
    [InlineData("c_xyz")]
    [InlineData("../c_0123456789abcdef")]
    public void UnknownIdsAreNotFound(string id)
    {
        var captures = new LiveCaptures();
        captures.Add([1], LiveCaptures.Jpeg);

        captures.TryGet(id, out _).ShouldBeFalse();
    }
}
