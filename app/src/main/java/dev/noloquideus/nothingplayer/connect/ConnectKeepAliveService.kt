package dev.noloquideus.nothingplayer.connect

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R

/** User-started local-device session remains visible while the app is backgrounded. */
class ConnectKeepAliveService:Service(){
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action==STOP){disconnect?.invoke();stopSelf();return START_NOT_STICKY}
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"Connect",NotificationManager.IMPORTANCE_LOW))
        val stop=PendingIntent.getService(this,73,Intent(this,ConnectKeepAliveService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open=PendingIntent.getActivity(this,74,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification=Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Nothing Player · Connect").setContentText("Local device session is active")
            .setOngoing(true).setContentIntent(open).addAction(Notification.Action.Builder(null,"Disconnect",stop).build()).build()
        ServiceCompat.startForeground(this,7519,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        return START_NOT_STICKY
    }
    override fun onTaskRemoved(rootIntent:Intent?){disconnect?.invoke();stopSelf()}
    companion object{
        private const val CHANNEL="connect_session"
        private const val STOP="dev.noloquideus.nothingplayer.CONNECT_STOP"
        @Volatile internal var disconnect:(()->Unit)?=null
        fun start(context:Context){context.startForegroundService(Intent(context,ConnectKeepAliveService::class.java))}
        fun stop(context:Context){context.stopService(Intent(context,ConnectKeepAliveService::class.java))}
    }
}
