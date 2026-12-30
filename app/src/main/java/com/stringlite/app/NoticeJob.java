package com.stringlite.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** The periodic look for something new. */
public class NoticeJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            Notifier.checkAll(getApplicationContext());
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
