package ai.isagi.assistant

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock

/** Handles explicit on-device commands. Unknown requests are reserved for the AI layer. */
class CommandRouter(private val context: Context, private val memory: MemoryStore) {
    data class Result(val message: String, val launchedSystemUi: Boolean = false)

    fun handle(raw: String): Result? {
        val command = raw.trim()
        val normalized = command.lowercase()

        val rememberPrefixes = listOf("remember that ", "remember ", "save this: ", "save note ")
        val prefix = rememberPrefixes.firstOrNull { normalized.startsWith(it) }
        if (prefix != null) {
            val note = command.drop(prefix.length).trim()
            return if (memory.add(note)) Result("I've saved that in your private on-device memory.")
            else Result("I couldn't save that. Notes must contain 1 to 500 characters.")
        }

        if (normalized in listOf("what do you remember", "show my memory", "read my memory", "what have i told you")) {
            val notes = memory.all()
            return if (notes.isEmpty()) Result("Your private memory is empty so far.")
            else Result("Here is what I remember: " + notes.joinToString(". "))
        }

        // Explicit web-search commands. This opens the user's chosen/default search app;
        // it does not scrape pages or claim to summarize results.
        val searchPrefixes = listOf("search online for ", "search for ", "look up ")
        val searchPrefix = searchPrefixes.firstOrNull { normalized.startsWith(it) }
        if (searchPrefix != null) {
            val query = command.drop(searchPrefix.length).trim()
            if (query.isBlank()) return Result("Tell me what you'd like me to search for.")
            return try {
                val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                    putExtra(SearchManager.QUERY, query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(searchIntent)
                } catch (_: Exception) {
                    val browserIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(browserIntent)
                }
                Result("I opened a web search for: $query. This first search feature opens results; reading and summarising pages is a later upgrade.", true)
            } catch (_: Exception) {
                Result("I couldn't open a search app or browser on this phone.")
            }
        }

        val timerMatch = Regex("(?:set )?timer(?: for)? (\\d{1,4})\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)", RegexOption.IGNORE_CASE)
            .find(command)
        if (timerMatch != null) {
            val amount = timerMatch.groupValues[1].toIntOrNull() ?: return Result("Please give me a valid timer length.")
            val unit = timerMatch.groupValues[2].lowercase()
            val multiplier = when {
                unit.startsWith("sec") -> 1
                unit.startsWith("min") -> 60
                else -> 3600
            }
            val seconds = amount.toLong() * multiplier
            if (amount <= 0 || seconds > 86400) {
                return Result("Choose a timer between 1 second and 24 hours.")
            }
            return try {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
                    putExtra(AlarmClock.EXTRA_MESSAGE, "ISAGI timer")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result("I opened your phone's timer screen for $amount $unit. Review it and start the timer there.", true)
            } catch (_: Exception) {
                Result("I couldn't open the timer app on this phone. You can still start a timer manually.")
            }
        }

        val alarmMatch = Regex("(?:set |create )?alarm(?: for)? (\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)
            .find(command)
        if (alarmMatch != null) {
            val rawHour = alarmMatch.groupValues[1].toIntOrNull() ?: return null
            val minute = alarmMatch.groupValues[2].ifBlank { "0" }.toIntOrNull() ?: 0
            val meridiem = alarmMatch.groupValues[3].lowercase()
            if (rawHour !in 1..12 || minute !in 0..59) {
                return Result("Please say an alarm time such as 7:30 AM or 6 PM.")
            }
            val hour = when (meridiem) {
                "am" -> if (rawHour == 12) 0 else rawHour
                "pm" -> if (rawHour == 12) 12 else rawHour + 12
                else -> rawHour
            }
            return try {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, "ISAGI reminder")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result("I opened your phone's alarm screen. Review the time and confirm it there.", true)
            } catch (_: Exception) {
                Result("I couldn't open the alarm app on this phone. You can still set the alarm manually.")
            }
        }

        return null
    }
}
