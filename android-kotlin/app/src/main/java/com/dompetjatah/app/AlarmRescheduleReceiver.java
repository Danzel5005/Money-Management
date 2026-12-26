package com.dompetjatah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.dompetjatah.app.data.Profiles;

public class AlarmRescheduleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        DailyAlarmReceiver.ensureChannel(context);
        for (Context profile : Profiles.allContexts(context)) DailyAlarmReceiver.scheduleNext(profile);
    }
}
