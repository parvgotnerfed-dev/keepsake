package com.keepsake.journal.offline;

import android.app.job.JobParameters;
import android.app.job.JobService;

public final class SyncJob extends JobService {
    private volatile JobParameters running;
    @Override public boolean onStartJob(JobParameters job){
        running=job;
        SyncManager.job(getApplicationContext(),retry->{
            if(running==job)jobFinished(job,retry);
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters job){
        running=null;
        return !SyncManager.active(this).isEmpty();
    }
}
