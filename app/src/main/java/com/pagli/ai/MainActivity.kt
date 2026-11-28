package com.pagli.ai
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.btnStart).setOnClickListener{
            if(!Settings.canDrawOverlays(this)){ startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
            else { startService(Intent(this, PagliFloatingService::class.java)); Assistant.start(this) }
        }
        findViewById<Button>(R.id.btnStop).setOnClickListener{ Assistant.stop(); stopService(Intent(this, PagliFloatingService::class.java)) }
    }
}
