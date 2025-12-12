package com.yourcompany.cbs.actions;

import org.openxava.actions.*;

public class CreateAction extends NewAction {
    @Override
    public void execute() throws Exception {
        super.execute();
        // Sau khi thực hiện hành động New, đổi sang view Create
        getView().setViewName("Create");
    }
}
