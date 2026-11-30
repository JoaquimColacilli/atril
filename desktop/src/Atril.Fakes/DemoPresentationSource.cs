using System.Text.Json;
using System.Text.Json.Serialization;
using Atril.Core.Identity;
using Atril.Core.Live;
using Atril.Core.Presentation;
using Atril.Core.Protocol;
using Atril.Core.Show;
using Atril.Core.State;

namespace Atril.Fakes;

public sealed record DemoSlide(int Index, string File, bool Hidden, int Clicks, string Notes);

public sealed record DemoFile(string Title, bool Loop, IReadOnlyList<DemoSlide> Slides, double? AspectRatio = null);

[JsonSourceGenerationOptions(PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase)]
[JsonSerializable(typeof(DemoFile))]
public sealed partial class DemoJsonContext : JsonSerializerContext;

public sealed class DemoPresentationSource : IPresentationSource, IDisposable
{
    private const double DefaultAspectRatio = 1.7778;

    private readonly StateStore _state;
    private readonly TimeProvider _time;
    private readonly LiveCaptures _captures;
    private readonly string _directory;
    private readonly DemoFile _file;
    private readonly ShowSequence _sequence;
    private readonly Lock _gate = new();
    private ITimer? _autoAdvance;
    private ShowStatus? _status;
    private ShowStatus _beforeScreen = ShowStatus.Running;
    private int _current = 1;
    private int _clicksDone;
    private DateTimeOffset _startedAt;
    private ScreenKey? _screenKey;
    private string? _screen;

    public DemoPresentationSource(StateStore state, TimeProvider time, LiveCaptures captures, string? directory = null)
    {
        ArgumentNullException.ThrowIfNull(state);
        ArgumentNullException.ThrowIfNull(time);
        ArgumentNullException.ThrowIfNull(captures);
        _state = state;
        _time = time;
        _captures = captures;
        _directory = Path.GetFullPath(directory ?? Path.Combine(AppContext.BaseDirectory, "demo"));
        _file = JsonSerializer.Deserialize(File.ReadAllText(Path.Combine(_directory, "demo.json")), DemoJsonContext.Default.DemoFile)
            ?? throw new InvalidDataException("demo.json is empty.");
        _sequence = ShowSequence.Create(
            _file.Slides.Select(slide => new SlideMeta(slide.Index, 255 + slide.Index, slide.Hidden)).ToArray(),
            new ShowSettings(ShowRange.All, 0, 0, null, _file.Loop));
        PresentationId = Atril.Core.Identity.PresentationId.Compute(new PresentationFingerprint(
            Path.Combine(_directory, "demo.json"),
            _file.Slides.Select(slide => 255 + slide.Index).ToArray(),
            null,
            null,
            0));
    }

    public string PresentationId { get; }

    public void Start()
    {
        lock (_gate)
        {
            _current = _file.Slides.First(slide => !slide.Hidden).Index;
            _clicksDone = 0;
            _status = ShowStatus.Running;
            _startedAt = _time.GetUtcNow();
        }

        Publish();
    }

    public void StartAutoAdvance(TimeSpan interval)
    {
        _autoAdvance?.Dispose();
        _autoAdvance = _time.CreateTimer(_ => Next(), null, interval, interval);
    }

    public void Next()
    {
        lock (_gate)
        {
            if (_status is null or ShowStatus.Ended)
            {
                RestartLocked();
            }
            else if (_status is ShowStatus.Black or ShowStatus.White)
            {
                _status = _beforeScreen;
            }
            else if (_clicksDone < Slide(_current).Clicks)
            {
                _clicksDone++;
            }
            else if (_sequence.Locate(_current).NextIndex is { } next)
            {
                _current = next;
                _clicksDone = 0;
            }
            else
            {
                _status = ShowStatus.Ended;
            }
        }

        Publish();
    }

    public void Previous()
    {
        lock (_gate)
        {
            if (_status is null)
            {
                return;
            }

            if (_status == ShowStatus.Ended)
            {
                _status = ShowStatus.Running;
            }
            else if (_clicksDone > 0)
            {
                _clicksDone--;
            }
            else
            {
                var previous = _file.Slides.LastOrDefault(slide => slide.Index < _current && !slide.Hidden);
                if (previous is not null)
                {
                    _current = previous.Index;
                    _clicksDone = previous.Clicks;
                }
            }
        }

        Publish();
    }

    public void ToggleBlack() => ToggleScreen(ShowStatus.Black);

    public void ToggleWhite() => ToggleScreen(ShowStatus.White);

    public void End()
    {
        lock (_gate)
        {
            _status = _status == ShowStatus.Ended ? null : ShowStatus.Ended;
        }

        Publish();
    }

    public string? FindSlideImage(string presentationId, int index)
    {
        if (presentationId != PresentationId)
        {
            return null;
        }

        var slide = _file.Slides.FirstOrDefault(candidate => candidate.Index == index);
        return slide is null ? null : Path.Combine(_directory, slide.File);
    }

    public void Prioritize(string presentationId, int index)
    {
    }

    public void Dispose() => _autoAdvance?.Dispose();

    private void ToggleScreen(ShowStatus screen)
    {
        lock (_gate)
        {
            if (_status is null or ShowStatus.Ended)
            {
                return;
            }

            if (_status == screen)
            {
                _status = _beforeScreen;
            }
            else
            {
                if (_status is ShowStatus.Running or ShowStatus.Paused)
                {
                    _beforeScreen = _status.Value;
                }

                _status = screen;
            }
        }

        Publish();
    }

    private void RestartLocked()
    {
        _current = _file.Slides.First(slide => !slide.Hidden).Index;
        _clicksDone = 0;
        _status = ShowStatus.Running;
        _startedAt = _time.GetUtcNow();
    }

    private void Publish()
    {
        HostContent content;
        lock (_gate)
        {
            content = new HostContent(PowerPointStatus.Connected, Presentation(), _status is null ? null : Show(_status.Value));
            content = content.WithScreen(Screen(content));
        }

        _state.Update(content);
    }

    private string? Screen(HostContent content)
    {
        var key = ScreenKey.Of(content);
        if (key is null || !key.Capturable)
        {
            _screenKey = null;
            _screen = null;
        }
        else if (key != _screenKey)
        {
            _screenKey = key;
            _screen = _captures.Add(File.ReadAllBytes(Path.Combine(_directory, Slide(_current).File)), LiveCaptures.Png).Path;
        }

        return _screen;
    }

    private PresentationInfo Presentation() =>
        new(PresentationId, _file.Title, _file.Slides.Count, _file.AspectRatio ?? DefaultAspectRatio, _file.Slides.Count);

    private ShowState Show(ShowStatus status)
    {
        var slide = Slide(_current);
        var point = _sequence.Locate(_current);
        var next = point.NextIndex is { } nextIndex ? Slide(nextIndex) : null;
        return new ShowState(
            status,
            _startedAt,
            point.Position,
            _sequence.Total,
            _file.Loop,
            new CurrentSlide(slide.Index, ImagePath(slide.Index), slide.Notes, slide.Hidden, new ClickProgress(_clicksDone, slide.Clicks)),
            next is null ? null : new NextSlide(next.Index, ImagePath(next.Index), next.Notes));
    }

    private DemoSlide Slide(int index) => _file.Slides.First(slide => slide.Index == index);

    private string ImagePath(int index) => $"/v1/presentations/{PresentationId}/slides/{index}.png";
}
