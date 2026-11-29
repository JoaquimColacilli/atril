using Atril.PowerPoint.Com;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.SelfTest;

internal static class TestPresentation
{
    private const int MsoTrue = -1;
    private const int HorizontalText = 1;
    private const int Animations = 3;

    public static PowerPointInterop.Presentation Build(
        ComScope scope,
        PowerPointInterop.Application application,
        int slideCount,
        int animatedSlide,
        int hiddenSlide,
        Func<int, string> notes)
    {
        ArgumentNullException.ThrowIfNull(scope);
        ArgumentNullException.ThrowIfNull(application);
        ArgumentNullException.ThrowIfNull(notes);

        var presentations = scope.Track(application.Presentations);
        var presentation = scope.Track((PowerPointInterop.Presentation)((dynamic)presentations).Add(MsoTrue));
        var setup = scope.Track(presentation.PageSetup);
        setup.SlideWidth = 960;
        setup.SlideHeight = 540;
        var slides = scope.Track(presentation.Slides);
        for (var index = 1; index <= slideCount; index++)
        {
            var slide = scope.Track(slides.Add(index, PowerPointInterop.PpSlideLayout.ppLayoutText));
            var shapes = scope.Track(slide.Shapes);
            var title = scope.Track(shapes[1]);
            scope.Track(scope.Track(title.TextFrame).TextRange).Text = $"Diapositiva {index}";
            SetNotes(scope, slide, notes(index));
            if (index == animatedSlide)
            {
                Animate(scope, slide, shapes);
            }

            if (index == hiddenSlide)
            {
                ((dynamic)scope.Track(slide.SlideShowTransition)).Hidden = MsoTrue;
            }
        }

        return presentation;
    }

    public static void SetNotes(ComScope scope, PowerPointInterop.Slide slide, string text)
    {
        ArgumentNullException.ThrowIfNull(scope);
        ArgumentNullException.ThrowIfNull(slide);
        ArgumentNullException.ThrowIfNull(text);

        var page = scope.Track(slide.NotesPage);
        var shapes = scope.Track(page.Shapes);
        var placeholders = scope.Track(shapes.Placeholders);
        for (var i = 1; i <= placeholders.Count; i++)
        {
            var shape = scope.Track(placeholders[i]);
            if (scope.Track(shape.PlaceholderFormat).Type == PowerPointInterop.PpPlaceholderType.ppPlaceholderBody)
            {
                scope.Track(scope.Track(shape.TextFrame).TextRange).Text = text.Replace('\n', '\r');
                return;
            }
        }
    }

    private static void Animate(ComScope scope, PowerPointInterop.Slide slide, PowerPointInterop.Shapes shapes)
    {
        var timeline = scope.Track(slide.TimeLine);
        var sequence = scope.Track(timeline.MainSequence);
        for (var point = 1; point <= Animations; point++)
        {
            var box = scope.Track((PowerPointInterop.Shape)((dynamic)shapes).AddTextbox(HorizontalText, 80, 120 + (point * 70), 600, 50));
            scope.Track(scope.Track(box.TextFrame).TextRange).Text = $"Punto {point}";
            scope.Track(sequence.AddEffect(
                box,
                PowerPointInterop.MsoAnimEffect.msoAnimEffectFade,
                PowerPointInterop.MsoAnimateByLevel.msoAnimateLevelNone,
                PowerPointInterop.MsoAnimTriggerType.msoAnimTriggerOnPageClick,
                -1));
        }
    }
}
