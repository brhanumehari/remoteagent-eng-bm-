package com.example.remoteagent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * MainActivity: Two-screen consent + configuration UI
 * - Screen 1: Mandatory first-launch consent screen with data type checklist
 * - Screen 2: Server IP/Port config, connection status, permission request UI
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private var agentClient: AgentClient? = null

    // Consent screen views
    private lateinit var consentScrollView: ScrollView
    private lateinit var consentCheckBox: CheckBox
    private lateinit var consentAgreeBtn: android.widget.Button

    // Config screen views
    private lateinit var configView: View
    private lateinit var serverIpEditText: EditText
    private lateinit var serverPortEditText: EditText
    private lateinit var connectBtn: android.widget.Button
    private lateinit var disconnectBtn: android.widget.Button
    private lateinit var statusTextView: TextView
    private lateinit var permissionTableLayout: TableLayout
    private lateinit var requestPermissionsBtn: android.widget.Button
    private lateinit var sessionIndicator: ImageView

    // Dangerous permissions to request
    private val dangerousPermissions = listOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.READ_PHONE_STATE
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updatePermissionStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("remoteagent", Context.MODE_PRIVATE)

        // Initialize UI views
        consentScrollView = findViewById(R.id.consentScrollView)
        consentCheckBox = findViewById(R.id.consentCheckBox)
        consentAgreeBtn = findViewById(R.id.consentAgreeBtn)

        configView = findViewById(R.id.configView)
        serverIpEditText = findViewById(R.id.serverIpEditText)
        serverPortEditText = findViewById(R.id.serverPortEditText)
        connectBtn = findViewById(R.id.connectBtn)
        disconnectBtn = findViewById(R.id.disconnectBtn)
        statusTextView = findViewById(R.id.statusTextView)
        permissionTableLayout = findViewById(R.id.permissionTableLayout)
        requestPermissionsBtn = findViewById(R.id.requestPermissionsBtn)
        sessionIndicator = findViewById(R.id.sessionIndicator)

        // Check if consent was given
        val consentGiven = prefs.getBoolean("consent_given", false)

        if (!consentGiven) {
            showConsentScreen()
        } else {
            showConfigScreen()
        }

        // Consent button listener
        consentAgreeBtn.setOnClickListener {
            if (consentCheckBox.isChecked) {
                prefs.edit().putBoolean("consent_given", true).apply()
                showConfigScreen()
            } else {
                Toast.makeText(this, "Please check the acknowledgment box", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        // Load saved server config
        serverIpEditText.setText(prefs.getString("server_ip", "192.168.1.10"))
        serverPortEditText.setText(prefs.getString("server_port", "9090"))

        // Connect button listener
        connectBtn.setOnClickListener {
            saveServerConfig()
            connectToServer()
        }

        // Disconnect button listener
        disconnectBtn.setOnClickListener {
            disconnectFromServer()
        }

        // Request permissions button listener
        requestPermissionsBtn.setOnClickListener {
            requestAllPermissions()
        }

        // Update permission status display
        updatePermissionStatus()
    }

    private fun showConsentScreen() {
        consentScrollView.visibility = View.VISIBLE
        configView.visibility = View.GONE
    }

    private fun showConfigScreen() {
        consentScrollView.visibility = View.GONE
        configView.visibility = View.VISIBLE
    }

    private fun saveServerConfig() {
        val ip = serverIpEditText.text.toString()
        val port = serverPortEditText.text.toString()
        prefs.edit()
            .putString("server_ip", ip)
            .putString("server_port", port)
            .apply()
    }

    private fun connectToServer() {
        val ip = serverIpEditText.text.toString()
        val port = serverPortEditText.text.toString().toIntOrNull() ?: 9090

        if (ip.isBlank()) {
            Toast.makeText(this, "Enter server IP", Toast.LENGTH_SHORT).show()
            return
        }

        connectBtn.isEnabled = false
        statusTextView.text = "Connecting..."

        // Create WebSocket client
        agentClient = AgentClient(ip, port, object : AgentClient.Callback {
            override fun onConnected() {
                runOnUiThread {
                    statusTextView.text = "✓ Connected"
                    connectBtn.isEnabled = false
                    disconnectBtn.isEnabled = true
                    sessionIndicator.visibility = View.VISIBLE
                }
                // Send hello message
                lifecycleScope.launch {
                    agentClient?.sendHello()
                }
            }

            override fun onDisconnected() {
                runOnUiThread {
                    statusTextView.text = "✗ Disconnected"
                    connectBtn.isEnabled = true
                    disconnectBtn.isEnabled = false
                    sessionIndicator.visibility = View.GONE
                }
            }

            override fun onError(error: String) {
                runOnUiThread {
                    statusTextView.text = "✗ Error: $error"
                    connectBtn.isEnabled = true
                    disconnectBtn.isEnabled = false
                    sessionIndicator.visibility = View.GONE
                }
            }

            override fun onCommandReceived(command: String, data: Map<String, Any>) {
                handleRemoteCommand(command, data)
            }
        })

        agentClient?.connect()
    }

    private fun disconnectFromServer() {
        agentClient?.disconnect()
        agentClient = null
    }

    private fun handleRemoteCommand(command: String, data: Map<String, Any>) {
        when (command) {
            "show_toast" -> {
                val text = data["text"] as? String ?: "No message"
                runOnUiThread {
                    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                }
            }
            "vibrate" -> {
                val ms = (data["ms"] as? Number)?.toLong() ?: 500
                DeviceController.vibrate(this, ms)
            }
            "open_url" -> {
                val url = data["url"] as? String ?: return
                DeviceController.openUrl(this, url)
            }
            "send_sms" -> {
                val number = data["number"] as? String ?: return
                val text = data["text"] as? String ?: return
                DeviceController.sendSms(this, number, text)
            }
            "make_call" -> {
                val number = data["number"] as? String ?: return
                DeviceController.makeCall(this, number)
            }
            "capture_photo" -> {
                // Trigger camera photo capture via StreamService
                if (hasPermission(Manifest.permission.CAMERA)) {
                    streamServiceCommand("capture_photo")
                } else {
                    agentClient?.sendError("Camera permission not granted")
                }
            }
            "start_video" -> {
                val fps = (data["fps"] as? Number)?.toInt() ?: 5
                if (hasPermission(Manifest.permission.CAMERA)) {
                    streamServiceCommand("start_video:$fps")
                } else {
                    agentClient?.sendError("Camera permission not granted")
                }
            }
            "stop_video" -> {
                streamServiceCommand("stop_video")
            }
            "start_audio" -> {
                if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
                    streamServiceCommand("start_audio")
                } else {
                    agentClient?.sendError("Audio permission not granted")
                }
            }
            "stop_audio" -> {
                streamServiceCommand("stop_audio")
            }
            "get_battery" -> {
                lifecycleScope.launch {
                    val battery = BatteryCollector.collect(this@MainActivity)
                    agentClient?.sendSensorData("battery", battery)
                }
            }
            "get_network" -> {
                lifecycleScope.launch {
                    val network = NetworkCollector.collect(this@MainActivity)
                    agentClient?.sendSensorData("network", network)
                }
            }
            "get_sim" -> {
                lifecycleScope.launch {
                    val sim = SimCollector.collect(this@MainActivity)
                    agentClient?.sendSensorData("sim", sim)
                }
            }
            "get_sensors" -> {
                lifecycleScope.launch {
                    val sensors = SensorCollector.collect(this@MainActivity)
                    agentClient?.sendSensorData("sensors", sensors)
                }
            }
            "get_contacts" -> {
                if (hasPermission(Manifest.permission.READ_CONTACTS)) {
                    lifecycleScope.launch {
                        val contacts = ContactsCollector.collect(this@MainActivity)
                        agentClient?.sendSensorData("contacts", contacts)
                    }
                } else {
                    agentClient?.sendError("Contacts permission not granted")
                }
            }
            "get_call_log" -> {
                if (hasPermission(Manifest.permission.READ_CALL_LOG)) {
                    lifecycleScope.launch {
                        val callLog = CallLogCollector.collect(this@MainActivity)
                        agentClient?.sendSensorData("call_log", callLog)
                    }
                } else {
                    agentClient?.sendError("Call log permission not granted")
                }
            }
            "get_messages" -> {
                if (hasPermission(Manifest.permission.READ_SMS)) {
                    lifecycleScope.launch {
                        val messages = SmsCollector.collect(this@MainActivity)
                        agentClient?.sendSensorData("messages", messages)
                    }
                } else {
                    agentClient?.sendError("SMS permission not granted")
                }
            }
            "get_location" -> {
                if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    lifecycleScope.launch {
                        val location = LocationCollector.collect(this@MainActivity)
                        agentClient?.sendSensorData("location", location)
                    }
                } else {
                    agentClient?.sendError("Location permission not granted")
                }
            }
        }
    }

    private fun streamServiceCommand(cmd: String) {
        // Send intent to StreamService
        val intent = Intent(this, StreamService::class.java)
        intent.action = "com.example.remoteagent.STREAM_CMD"
        intent.putExtra("command", cmd)
        startService(intent)
    }

    private fun requestAllPermissions() {
        val toRequest = dangerousPermissions.filter {
            !hasPermission(it)
        }.toTypedArray()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            toRequest + arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest)
        } else {
            Toast.makeText(this, "All permissions already granted", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePermissionStatus() {
        permissionTableLayout.removeAllViews()

        // Add header row
        val headerRow = TableRow(this)
        headerRow.addView(createTableCell("Permission", true))
        headerRow.addView(createTableCell("Status", true))
        permissionTableLayout.addView(headerRow)

        // Add permission rows
        dangerousPermissions.forEach { permission ->
            val row = TableRow(this)
            val granted = hasPermission(permission)
            val status = if (granted) "✓ Granted" else "✗ Denied"
            val statusColor =
                if (granted) android.graphics.Color.GREEN else android.graphics.Color.RED

            row.addView(createTableCell(permissionName(permission), false))
            row.addView(createTableCell(status, false, statusColor))
            permissionTableLayout.addView(row)
        }
    }

    private fun createTableCell(text: String, isHeader: Boolean, color: Int? = null): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = if (isHeader) 14f else 12f
            setTextColor(color ?: android.graphics.Color.BLACK)
            setPadding(16, 8, 16, 8)
            if (isHeader) setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = TableRow.LayoutParams().apply {
                weight = 1f
            }
        }
    }

    private fun permissionName(permission: String): String = permission.split(".").last()

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        super.onDestroy()
        agentClient?.disconnect()
    }
}
