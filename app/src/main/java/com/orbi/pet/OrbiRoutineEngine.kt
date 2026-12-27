package com.orbi.pet

import java.util.Calendar

/**
 * Daily autonomous life routine engine for all pets/characters.
 * Maps real local clock time (or user-selected preview override) to lively daily activities:
 * Morning Chai, Morning Exercise/Yoga, Garden Walk, Afternoon Lunch, Playtime,
 * Evening Chai, Evening Stroll, Wind-down, and Sleep.
 */
object OrbiRoutineEngine {

    enum class Activity(
        val key: String,
        val badge: String,
        val emote: String,
        val prefersGarden: Boolean
    ) {
        SLEEP("sleep", "😴 Sleep", "💤", false),
        CHAI_MORNING("chai_morning", "☕ Morning Chai", "☕", false),
        EXERCISE("exercise", "🤸 Exercise", "💪", true),
        GARDEN_WALK("garden_walk", "🌿 Garden Walk", "🌸", true),
        LUNCH("lunch", "🍱 Lunch Time", "🍱", false),
        PLAY("play", "⚽ Playtime", "⚽", true),
        CHAI_EVENING("chai_evening", "🍵 Evening Chai", "☕", true),
        STROLL("stroll", "🌆 Evening Stroll", "✨", true),
        RELAX("relax", "📖 Cozy Chill", "🌙", false);
    }

    fun resolve(overrideKey: String, sleepHour: Int, wakeHour: Int): Activity {
        when (overrideKey) {
            "chai_morning" -> return Activity.CHAI_MORNING
            "exercise" -> return Activity.EXERCISE
            "garden_walk" -> return Activity.GARDEN_WALK
            "lunch" -> return Activity.LUNCH
            "play" -> return Activity.PLAY
            "chai_evening" -> return Activity.CHAI_EVENING
            "stroll" -> return Activity.STROLL
            "relax" -> return Activity.RELAX
            "sleep" -> return Activity.SLEEP
            "idle" -> return Activity.GARDEN_WALK
        }

        val cal = Calendar.getInstance()
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val h = cal.get(Calendar.HOUR_OF_DAY)

        // Respect custom sleep/wake window first
        val sleeping = if (sleepHour == wakeHour) {
            false
        } else if (sleepHour > wakeHour) {
            h >= sleepHour || h < wakeHour
        } else {
            h in sleepHour until wakeHour
        }
        if (sleeping) return Activity.SLEEP

        val wakeMin = wakeHour * 60
        val sinceWake = (mins - wakeMin + 1440) % 1440

        return when {
            sinceWake in 0 until 90 -> Activity.CHAI_MORNING         // e.g. 6:00–7:30 AM
            sinceWake in 90 until 180 -> Activity.EXERCISE           // e.g. 7:30–9:00 AM
            mins in 720 until 840 -> Activity.LUNCH                  // 12:00–2:00 PM
            mins in 840 until 990 -> Activity.PLAY                   // 2:00–4:30 PM
            mins in 990 until 1110 -> Activity.CHAI_EVENING          // 4:30–6:30 PM
            mins in 1110 until 1260 -> Activity.STROLL               // 6:30–9:00 PM
            mins in 1260 until 1440 -> Activity.RELAX                // 9:00 PM–sleep
            else -> Activity.GARDEN_WALK                             // 9:00 AM–12:00 PM
        }
    }

    /** Returns a friendly visitor pet compatible with the selected active pet. */
    fun pickFriendFor(activePet: String, randomIndex: Int): String {
        val landFriends = listOf("orbi", "dog", "cat", "bunny", "panda", "fox", "bear", "frog", "alien", "bird", "owl", "parrot", "peacock", "eagle", "penguin")
        val oceanFriends = listOf("clownfish", "goldfish", "jellyfish", "dolphin")
        val pool = if (activePet in oceanFriends) {
            oceanFriends.filter { it != activePet }
        } else {
            landFriends.filter { it != activePet }
        }
        if (pool.isEmpty()) return if (activePet == "orbi") "cat" else "orbi"
        val idx = ((randomIndex % pool.size) + pool.size) % pool.size
        return pool[idx]
    }

    fun meetingEmoteFor(activity: Activity, tickSeed: Int): String = when (activity) {
        Activity.CHAI_MORNING, Activity.CHAI_EVENING -> if (tickSeed % 2 == 0) "☕" else "👋"
        Activity.LUNCH -> if (tickSeed % 2 == 0) "🍱" else "😋"
        Activity.EXERCISE -> if (tickSeed % 2 == 0) "💪" else "🙌"
        Activity.PLAY -> if (tickSeed % 2 == 0) "⚽" else "🎉"
        Activity.GARDEN_WALK -> if (tickSeed % 2 == 0) "🌸" else "👋"
        Activity.STROLL -> if (tickSeed % 2 == 0) "✨" else "🙏"
        else -> {
            val emotes = arrayOf("👋", "❤️", "✨", "😄", "🙏", "🌸")
            emotes[((tickSeed % emotes.size) + emotes.size) % emotes.size]
        }
    }
}
