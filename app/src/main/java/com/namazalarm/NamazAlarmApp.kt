package com.namazalarm

import android.app.Application
import com.namazalarm.alarm.AlarmScheduler

class NamazAlarmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AlarmScheduler.createChannels(this)
    }
}
