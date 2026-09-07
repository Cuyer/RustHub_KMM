package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

/**
 * The diagnostic facts that go into an ad report, and nothing else.
 *
 * App Store guideline 2.5.18 requires that an app containing ads let the user report
 * an inappropriate or age-inappropriate one. What the support inbox needs to act on
 * such a report is which build the user is on and roughly when they saw it; what it
 * must never receive is anything identifying the person who sent it. RustHub knows a
 * username, an email, a Steam id, an obfuscated purchase id and a list of followed
 * servers, and none of that helps the ad network pull an offending creative. The test
 * beside this file is what keeps a future field from quietly crossing that line.
 *
 * Deliberately a plain snapshot rather than a reference to anything live: the body is
 * composed once, at the moment the user taps, and handed to the mail app. Nothing here
 * can change under it afterwards.
 */
@Immutable
data class AdReportContext(
    /** The user-visible version, e.g. "1.8.5". */
    val versionName: String,
    /** The build number behind that version. */
    val versionCode: Long,
    /** "debug" or "release" — a report from a debug build is not a real one. */
    val buildType: String,
    /** The platform the report came from, so one inbox can serve both. */
    val platform: String,
    /** The app's current language tag, which is also the ad's targeting locale. */
    val languageTag: String,
    /** When the user tapped, in wall-clock millis. */
    val occurredAtEpochMillis: Long,
)

/**
 * The localized lines of the report body.
 *
 * The prompt is the user's, so it is translated; the field labels below the separator
 * stay in one language on purpose, because a support inbox that has to read eight
 * spellings of "version" is worse for the person answering than an English label is
 * for the person reporting. The user's own description, written in their language
 * under the prompt, is the part that carries the meaning.
 */
@Immutable
data class AdReportLabels(
    /** Asks the user to describe the ad and where it appeared. */
    val prompt: String,
)

/**
 * Builds the prefilled body of an ad report.
 *
 * The user's cursor lands under [AdReportLabels.prompt] and above the diagnostics, so
 * the first thing they type is the thing that matters and the technical block is out
 * of their way but still attached.
 */
fun adReportBody(context: AdReportContext, labels: AdReportLabels): String = buildString {
    appendLine(labels.prompt)
    appendLine()
    appendLine()
    appendLine("---")
    appendLine("app: ${context.versionName} (${context.versionCode}) ${context.buildType}")
    appendLine("platform: ${context.platform}")
    appendLine("language: ${context.languageTag}")
    append("reported at: ${context.occurredAtEpochMillis}")
}
