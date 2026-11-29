using System.Globalization;
using System.Runtime.InteropServices;
using Atril.Core.Identity;
using Atril.Core.Show;
using Atril.PowerPoint.Com;
using Microsoft.CSharp.RuntimeBinder;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.Adapter;

internal static class PresentationReader
{
    private const int MsoTrue = -1;

    public static string Key(ComScope scope, PowerPointInterop.Presentation presentation, int regeneration, out string fullName, out FileInfo? file)
    {
        fullName = presentation.FullName;
        var slides = scope.Track(presentation.Slides);
        file = TryFile(fullName);
        return string.Join(
            '|',
            fullName,
            slides.Count.ToString(CultureInfo.InvariantCulture),
            (file?.LastWriteTimeUtc.Ticks ?? 0).ToString(CultureInfo.InvariantCulture),
            (file?.Length ?? 0).ToString(CultureInfo.InvariantCulture),
            regeneration.ToString(CultureInfo.InvariantCulture));
    }

    public static PresentationModel Read(ComScope scope, PowerPointInterop.Presentation presentation, string fullName, FileInfo? file, int regeneration)
    {
        var slides = scope.Track(presentation.Slides);
        var count = slides.Count;
        var models = new List<SlideModel>(count);
        for (var i = 1; i <= count; i++)
        {
            using var slideScope = new ComScope();
            var slide = slideScope.Track(slides[i]);
            var transition = slideScope.Track(slide.SlideShowTransition);
            var hidden = IsTrue(((dynamic)transition).Hidden);
            models.Add(new SlideModel(new SlideMeta(slide.SlideIndex, slide.SlideID, hidden), Notes(slideScope, slide)));
        }

        var setup = scope.Track(presentation.PageSetup);
        var aspectRatio = setup.SlideHeight > 0 ? Math.Round(setup.SlideWidth / setup.SlideHeight, 4) : 1.7778;
        var settings = Settings(scope, presentation);
        var id = PresentationId.Compute(new PresentationFingerprint(
            fullName,
            models.Select(model => model.Meta.SlideId).ToArray(),
            file?.LastWriteTimeUtc,
            file?.Length,
            regeneration));

        return new PresentationModel(id, Title(presentation.Name), models, aspectRatio, settings);
    }

    public static PresentationModel RefreshNotes(ComScope scope, PowerPointInterop.Presentation presentation, PresentationModel model, IEnumerable<int> indexes)
    {
        var slides = scope.Track(presentation.Slides);
        var updated = model.Slides.ToList();
        foreach (var index in indexes.Distinct())
        {
            var position = updated.FindIndex(slide => slide.Meta.Index == index);
            if (position < 0)
            {
                continue;
            }

            using var slideScope = new ComScope();
            var slide = slideScope.Track(slides[index]);
            updated[position] = updated[position] with { Notes = Notes(slideScope, slide) };
        }

        return model with { Slides = updated };
    }

    public static string Notes(ComScope scope, PowerPointInterop.Slide slide)
    {
        var page = scope.Track(slide.NotesPage);
        var shapes = scope.Track(page.Shapes);
        var placeholders = scope.Track(shapes.Placeholders);
        for (var i = 1; i <= placeholders.Count; i++)
        {
            var shape = scope.Track(placeholders[i]);
            var format = scope.Track(shape.PlaceholderFormat);
            if (format.Type != PowerPointInterop.PpPlaceholderType.ppPlaceholderBody)
            {
                continue;
            }

            if (!IsTrue(((dynamic)shape).HasTextFrame))
            {
                return string.Empty;
            }

            var frame = scope.Track(shape.TextFrame);
            var range = scope.Track(frame.TextRange);
            return NotesText.Normalize(range.Text ?? string.Empty);
        }

        return string.Empty;
    }

    public static bool IsTrue(object? value) =>
        value is not null && Convert.ToInt32(value, CultureInfo.InvariantCulture) == MsoTrue;

    public static bool TryLateBoolean(object target, Func<dynamic, object?> read, out bool value)
    {
        try
        {
            value = IsTrue(read(target));
            return true;
        }
        catch (RuntimeBinderException)
        {
        }
        catch (COMException exception) when (ComErrors.Classify(exception.HResult) == ComFailure.MissingMember)
        {
        }

        value = false;
        return false;
    }

    private static ShowSettings Settings(ComScope scope, PowerPointInterop.Presentation presentation)
    {
        var settings = scope.Track(presentation.SlideShowSettings);
        var range = PowerPointMaps.Range((int)settings.RangeType);
        TryLateBoolean(settings, late => late.LoopUntilStopped, out var loop);
        IReadOnlyList<int>? custom = null;
        if (range == ShowRange.Custom)
        {
            var named = scope.Track(settings.NamedSlideShows);
            var show = scope.Track(named[settings.SlideShowName]);
            custom = show.SlideIDs is Array ids
                ? ids.Cast<object>().Select(id => Convert.ToInt32(id, CultureInfo.InvariantCulture)).ToArray()
                : null;
        }

        return new ShowSettings(range, settings.StartingSlide, settings.EndingSlide, custom, loop);
    }

    private static string Title(string name)
    {
        var title = Path.GetFileNameWithoutExtension(name);
        return string.IsNullOrWhiteSpace(title) ? name : title;
    }

    private static FileInfo? TryFile(string fullName)
    {
        try
        {
            return File.Exists(fullName) ? new FileInfo(fullName) : null;
        }
        catch (ArgumentException)
        {
            return null;
        }
        catch (IOException)
        {
            return null;
        }
    }
}
