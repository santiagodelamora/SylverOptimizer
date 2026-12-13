using System.Collections;
using System.Globalization;
using System.Resources;
using System.Text.RegularExpressions;
using SylverOptimizer.Resources;

namespace SylverOptimizer.Tests;

/// <summary>
/// UI texts live in Resources\Strings.resx (Spanish, the default language) and Resources\Strings.en.resx
/// (English). Every text must exist in both with the same placeholders.
/// </summary>
public class LocalizationTests
{
    private static readonly Regex Placeholder = new(@"\{(\d+)[^}]*\}", RegexOptions.Compiled);

    /// <summary>Reads a single resource file, without falling back to the default language.</summary>
    private static Dictionary<string, string> LoadStrings(CultureInfo culture)
    {
        ResourceSet set = Strings.ResourceManager.GetResourceSet(culture, createIfNotExists: true, tryParents: false)
            ?? throw new InvalidOperationException($"No resources for '{culture.Name}'.");

        return set.Cast<DictionaryEntry>().ToDictionary(e => (string)e.Key, e => (string)e.Value!);
    }

    private static Dictionary<string, string> Spanish => LoadStrings(CultureInfo.InvariantCulture);

    private static Dictionary<string, string> English => LoadStrings(CultureInfo.GetCultureInfo("en"));

    private static SortedSet<string> PlaceholderIndexes(string text) =>
        new(Placeholder.Matches(text).Select(m => m.Groups[1].Value));

    [Fact]
    public void EveryText_ExistsInSpanishAndEnglish()
    {
        var spanish = Spanish;
        var english = English;

        Assert.Empty(spanish.Keys.Except(english.Keys));
        Assert.Empty(english.Keys.Except(spanish.Keys));
        Assert.All(english, entry => Assert.False(string.IsNullOrWhiteSpace(entry.Value), entry.Key));
    }

    [Fact]
    public void EveryTranslation_KeepsThePlaceholders()
    {
        var english = English;

        foreach (var (key, spanishText) in Spanish)
        {
            // A key missing in English is reported by EveryText_ExistsInSpanishAndEnglish
            if (!english.TryGetValue(key, out string? englishText))
            {
                continue;
            }

            Assert.True(
                PlaceholderIndexes(spanishText).SetEquals(PlaceholderIndexes(englishText)),
                $"{key}: the {{0}}, {{1}}... placeholders differ between Spanish and English.");
        }
    }

    [Fact]
    public void EveryText_IsAValidFormatString()
    {
        foreach (var texts in new[] { Spanish, English })
        {
            foreach (var (key, text) in texts)
            {
                object[] args = Enumerable.Repeat<object>(1.0, PlaceholderIndexes(text).Count).ToArray();
                var exception = Record.Exception(() => string.Format(CultureInfo.InvariantCulture, text, args));
                Assert.True(exception == null, $"{key}: {exception?.Message}");
            }
        }
    }

    [Theory]
    [InlineData("en-US", "⚙️ Settings")]
    [InlineData("en-GB", "⚙️ Settings")]
    [InlineData("es-MX", "⚙️ Configuración")]
    [InlineData("es-ES", "⚙️ Configuración")]
    [InlineData("fr-FR", "⚙️ Configuración")]
    public void WindowsLanguage_SelectsEnglishOrFallsBackToSpanish(string cultureName, string expected)
    {
        Assert.Equal(expected, Strings.ResourceManager.GetString("Nav_Settings", CultureInfo.GetCultureInfo(cultureName)));
    }
}
