package com.mera.assistant

import org.json.JSONArray
import org.json.JSONObject

object Agent {
    private const val SYSTEM = """You control an Android phone for the user through an accessibility service.
The user speaks Hindi/Hinglish/English. You see the current screen as a text list; items marked [tap] are clickable, [input] are text fields, [scroll] are scrollable.
Reply with ONLY one JSON object per turn, no other text. Actions:
{"action":"open_app","app":"WhatsApp"}
{"action":"tap","text":"exact visible text or description"}
{"action":"type","text":"text to type in focused or first input field"}
{"action":"enter"}  (press enter/search/send on keyboard)
{"action":"scroll","dir":"down"}  (down or up)
{"action":"back"} {"action":"home"} {"action":"recents"} {"action":"notifications"} {"action":"quick_settings"}
{"action":"volume","dir":"up"}  (up or down)
{"action":"wait"}
{"action":"done","say":"short reply to the user in the user's language"}
Rules: The screen at the start may be this assistant app itself: use home or open_app first. Take one step at a time and check the screen after each. When the task is finished or impossible, use done.
For payments, sending money, deleting data, or anything irreversible, do NOT do it: use done and ask the user to confirm by giving a more specific command."""

    fun run(command: String, key: String, log: (String) -> Unit, speak: (String) -> Unit) {
        Thread {
            val svc = AssistantService.instance
            if (svc == null) {
                log("Pehle Accessibility service ON karo.")
                return@Thread
            }
            try {
                val history = JSONArray()
                var userMsg = "Command: $command\n\nScreen:\n" + svc.screenText()
                var finished = false
                for (step in 1..15) {
                    history.put(JSONObject().put("role", "user").put("content", userMsg))
                    val reply = Claude.ask(key, SYSTEM, history)
                    history.put(JSONObject().put("role", "assistant").put("content", reply))
                    val obj = JSONObject(reply.substring(reply.indexOf('{'), reply.lastIndexOf('}') + 1))
                    if (obj.optString("action") == "done") {
                        val say = obj.optString("say", "Ho gaya")
                        log(say)
                        speak(say)
                        finished = true
                        break
                    }
                    log("Step $step: " + obj.toString())
                    val result = svc.perform(obj)
                    Thread.sleep(1500)
                    userMsg = "Result: $result\n\nScreen:\n" + svc.screenText()
                }
                if (!finished) log("15 steps mein poora nahi hua, ruk gaya.")
            } catch (e: Exception) {
                log("Error: " + e.message)
            }
        }.start()
    }
}
