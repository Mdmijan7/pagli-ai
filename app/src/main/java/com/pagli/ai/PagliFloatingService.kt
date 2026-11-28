package com.pagli.ai
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.ImageView
class PagliFloatingService : Service() {
    private var wm: WindowManager? = null
    private var view: View? = null
    override fun onCreate(){
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        view = LayoutInflater.from(this).inflate(R.layout.layout_floating_pagli, null)
        val img = view!!.findViewById<ImageView>(R.id.pagliImg)
        val close = view!!.findViewById<ImageView>(R.id.btnClose)
        val params = WindowManager.LayoutParams(320,380, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.TOP or Gravity.START; params.x=100; params.y=400
        wm!!.addView(view, params)
        val walk = TranslateAnimation(0f,20f,0f,0f); walk.duration=800; walk.repeatMode=Animation.REVERSE; walk.repeatCount=Animation.INFINITE; img.startAnimation(walk)
        close.setOnClickListener{ Assistant.stop(); stopSelf() }
        img.setOnClickListener{ Assistant.start(this) }
        var lx=0; var ly=0
        view!!.setOnTouchListener{ _, ev -> when(ev.action){ MotionEvent.ACTION_DOWN->{lx=ev.rawX.toInt(); ly=ev.rawY.toInt()}; MotionEvent.ACTION_MOVE->{params.x+=ev.rawX.toInt()-lx; params.y+=ev.rawY.toInt()-ly; wm!!.updateViewLayout(view, params); lx=ev.rawX.toInt(); ly=ev.rawY.toInt()} }; true }
    }
    override fun onDestroy(){ super.onDestroy(); try{ wm?.removeView(view) }catch(_:Exception){} }
    override fun onBind(i: Intent?): IBinder? = null
}
