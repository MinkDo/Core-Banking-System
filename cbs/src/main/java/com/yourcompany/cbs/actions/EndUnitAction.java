package com.yourcompany.cbs.actions;

import org.openxava.actions.*;
import org.openxava.jpa.*;

import com.yourcompany.cbs.model.*;
import com.yourcompany.cbs.server.*;

public class EndUnitAction extends ViewBaseAction {

    @Override
    public void execute() throws Exception {
        RdxUnit unit = (RdxUnit) getView().getEntity();

        if (unit == null) {
            addError("No unit selected");
            return;
        }

        // 🔹 Dừng socket
        RdxSocketManager.stopServer();

        // 🔹 Reset trạng thái DB
        unit.setStarted(false);
        unit.setPostponed(false);

        XPersistence.getManager().merge(unit);
        XPersistence.commit();

        addMessage("Unit stopped successfully");
        getView().refresh();
    }
}
