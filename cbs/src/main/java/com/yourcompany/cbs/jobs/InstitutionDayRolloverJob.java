package com.yourcompany.cbs.jobs;

import java.time.*;
import java.util.*;

import javax.persistence.*;

import org.quartz.*;

import com.yourcompany.cbs.model.*;

/**
 * Quartz job tự động rollover ngày hoạt động của Institution mỗi đêm.
 * - curOperDay = nextOperDay
 * - nextOperDay = ngày làm việc tiếp theo (bỏ qua thứ 7, CN)
 */
public class InstitutionDayRolloverJob implements Job {

    @PersistenceContext
    private EntityManager em;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        // Lấy toàn bộ Institution
        List<Institution> institutions =
            em.createQuery("FROM Institution", Institution.class).getResultList();

        for (Institution inst : institutions) {
            LocalDate cur = inst.getNextOperDay();
            if (cur == null) {
                // Nếu chưa có nextOperDay thì lấy hôm nay làm mốc
                cur = LocalDate.now();
            }

            inst.setCurOperDay(cur);

            // Tính ngày làm việc kế tiếp (bỏ qua cuối tuần)
            LocalDate next = calculateNextOperDay(cur);
            inst.setNextOperDay(next);

            em.merge(inst);
        }

        System.out.println("✅ InstitutionDayRolloverJob executed successfully at " + LocalDateTime.now());
    }

    /**
     * Tính ngày làm việc kế tiếp (bỏ qua thứ 7, CN)
     */
    private LocalDate calculateNextOperDay(LocalDate current) {
        LocalDate next = current.plusDays(1);
        while (next.getDayOfWeek() == DayOfWeek.SATURDAY || next.getDayOfWeek() == DayOfWeek.SUNDAY) {
            next = next.plusDays(1);
        }
        return next;
    }
}
