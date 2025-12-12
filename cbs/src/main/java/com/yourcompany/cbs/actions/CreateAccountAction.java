package com.yourcompany.cbs.actions;

import org.openxava.actions.*;

import com.yourcompany.cbs.model.*;

public class CreateAccountAction extends NewAction {

    private String viewObject; // cần nếu trong controllers.xml có viewObject="accounts"

    public String getViewObject() {
        return viewObject;
    }

    public void setViewObject(String viewObject) {
        this.viewObject = viewObject;
    }

    @Override
    public void execute() throws Exception {
        // Gọi NewAction để tạo entity Account mới và mở form Create
        super.execute();

        try {
            // Lấy ChartOfAccount hiện tại (màn hình cha)
            Object parent = getPreviousView().getEntity();
            if (!(parent instanceof ChartOfAccount)) return;

            ChartOfAccount chart = (ChartOfAccount) parent;

            // Lấy entity Account mới (đang mở form Create)
            Object entity = getView().getEntity();
            if (!(entity instanceof Account)) return;

            Account acct = (Account) entity;

            // Gán ChartOfAccount vào Account mới
            acct.setChartOfAcct(chart);
            getView().setValue("chartOfAcct.id", chart.getId());

            // Gán Institution (nếu có)
            if (chart.getInst() != null) {
                acct.setInstitution(chart.getInst());
                getView().setValue("institution.id", chart.getInst().getId());
                getView().setValue("institution.name", chart.getInst().getName());
            }

            // Gán Currency (nếu có)
            if (chart.getAccountSetting() != null && chart.getAccountSetting().getCcy() != null) {
                acct.setCcy(chart.getAccountSetting().getCcy());
                getView().setValue("ccy", chart.getAccountSetting().getCcy());
            }

            // Nếu muốn, có thể set sẵn trạng thái mặc định
            acct.setStatus("ACTIVE");
            getView().setValue("status", "ACTIVE");

            // Nếu bạn có rule để auto set ngày mở
            acct.setOpenDay(java.time.LocalDate.now());
            getView().setValue("openDay", acct.getOpenDay());

        } catch (Exception e) {
            System.err.println("[CreateAccountAction] Prefill error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
