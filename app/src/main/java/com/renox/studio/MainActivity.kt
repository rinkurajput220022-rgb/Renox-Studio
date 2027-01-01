package com.renox.studio

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private var lockedPlanContent: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etApiKey = findViewById<EditText>(R.id.etApiKey)
        val etTopic = findViewById<EditText>(R.id.etTopic)
        val btnGenerate = findViewById<Button>(R.id.btnGenerate)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val tvOutput = findViewById<TextView>(R.id.tvOutput)
        val btnApprove = findViewById<Button>(R.id.btnApprove)

        val prefs = getSharedPreferences("RenoxPrefs", Context.MODE_PRIVATE)
        etApiKey.setText(prefs.getString("gemini_key", ""))

        btnGenerate.setOnClickListener {
            val apiKey = etApiKey.text.toString().trim()
            val topic = etTopic.text.toString().trim()

            if (apiKey.isEmpty() || topic.isEmpty()) {
                Toast.makeText(this, "API Key aur Topic dono dalein!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit().putString("gemini_key", apiKey).apply()
            tvStatus.text = "Status: AI Researching & Building Pre-Flight Pack..."
            btnGenerate.isEnabled = false
            btnApprove.visibility = View.GONE

            thread {
                try {
                    val result = callGeminiResearch(apiKey, topic)
                    lockedPlanContent = result
                    runOnUiThread {
                        tvStatus.text = "Status: Pre-Flight Pack Ready! Review & Approve below."
                        tvOutput.text = result
                        btnGenerate.isEnabled = true
                        btnApprove.visibility = View.VISIBLE
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        tvStatus.text = "Error: ${e.message}"
                        btnGenerate.isEnabled = true
                    }
                }
            }
        }

        btnApprove.setOnClickListener {
            val file = File(filesDir, "locked_preflight_plan.txt")
            file.writeText(lockedPlanContent)
            tvStatus.text = "LOCKED & SAVED! Phase 2 (Auto-Record) ke liye taiyar."
            Toast.makeText(this, "Plan Locked Successfully!", Toast.LENGTH_LONG).show()
        }
    }

    private fun callGeminiResearch(apiKey: String, topic: String): String {
        val endpoint = "https://googleapis.com"
        val prompt = """
            You are Renox Studio's Mobile Tutorial Architect.
            Topic: "$topic"
            Create a strict 3-part Pre-Flight Pack for an Android screen recording tutorial:
            1. VERIFIED RESEARCH NOTES: Key facts, free limits, and flag anything uncertain.
            2. HINGLISH VOICEOVER SCRIPT: Hook -> Step-by-step Hinglish explanation -> Outro (with timestamps).
            3. EXACT ACTION JSON: A clean JSON array of steps using types: "open_url", "wait", "tap_text", "type_slow", "scroll", "checkpoint" (for logins/OTPs/CAPTCHAs).
            Keep URLs and prompts 100% copy-ready with zero placeholders.
        """.trimIndent()

        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
        }

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
            outputStream.write(payload.toString().toByteArray())
        }

        val responseCode = conn.responseCode
        val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
        val responseText = stream.bufferedReader().use { it.readText() }

        if (responseCode !in 200..299) {
            throw Exception("API Error ($responseCode): $responseText")
        }

        val jsonResp = JSONObject(responseText)
        return jsonResp.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
    }
}
