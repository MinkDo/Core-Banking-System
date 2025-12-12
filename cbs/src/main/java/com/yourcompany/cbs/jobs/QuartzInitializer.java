package com.yourcompany.cbs.jobs;

import javax.servlet.*;

import org.quartz.*;
import org.quartz.impl.*;

public class QuartzInitializer implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            JobDetail job = JobBuilder.newJob(InstitutionDayRolloverJob.class)
                    .withIdentity("rolloverJob", "institution")
                    .build();

            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity("dailyTrigger", "institution")
                    .withSchedule(CronScheduleBuilder.dailyAtHourAndMinute(0, 0)) // 0h00 mỗi ngày
                    .build();

            Scheduler scheduler = new StdSchedulerFactory().getScheduler();
            scheduler.start();
            scheduler.scheduleJob(job, trigger);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) { }
}
