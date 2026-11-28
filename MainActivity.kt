package com.mera.assistant

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.ViewGroup
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var keyBox: EditText
    private lateinit var cmdBox: EditText
    private lateinit var logView: TextView
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { tts?.language = Locale("hi", "IN") }
        val prefs = getSharedPreferences("p", MODE_PRIVATE)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 60, 40, 40) }
        fun btn(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            setOnClickListener { onClick() }
            root.addView(this)
        }

        keyBox = EditText(this).apply {
            hint = "Claude API key (sk-ant-...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("key", ""))
        }
        root.addView(keyBox)
        btn("1. Accessibility ON karo") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        cmdBox = EditText(this).apply { hint = "Command likho, jaise: WhatsApp kholo" }
        root.addView(cmdBox)
        btn("🎤 Bolo") { listen() }
        btn("▶ Chalao") { runCommand() }
        logView = TextView(this)
        root.addView(ScrollView(this).apply {
            addView(logView)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        })
        setContentView(root)
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        try { startActivityForResult(i, 1) } catch (e: Exception) { log("Voice input available nahi hai, command type karo.") }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) {
            val t = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
            cmdBox.setText(t)
            runCommand()
        }
    }

    private fun runCommand() {
        val key = keyBox.text.toString().trim()
        val cmd = cmdBox.text.toString().trim()
        if (key.isEmpty() || cmd.isEmpty()) { log("API key aur command dono chahiye."); return }
        getSharedPreferences("p", MODE_PRIVATE).edit().putString("key", key).apply()
        log("> $cmd")
        Agent.run(cmd, key, { log(it) }, { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "x") })
    }

    private fun log(s: String) = runOnUiThread { logView.append(s + "\n") }
}
