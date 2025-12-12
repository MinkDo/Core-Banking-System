package com.yourcompany.cbs.actions;

import org.openxava.actions.*;
import org.openxava.jpa.*;

import com.yourcompany.cbs.model.*;
import com.yourcompany.cbs.server.*;

public class StartUnitAction extends ViewBaseAction {

    @Override
    public void execute() throws Exception {
        RdxUnit unit = (RdxUnit) getView().getEntity();

        if (unit == null) {
            addError("No unit selected");
            return;
        }

        if (unit.getIsoUnit() == null || unit.getIsoUnit().getExtportaddress() == null) {
            addError("No port address configured in External Port");
            return;
        }

        String address = unit.getIsoUnit().getExtportaddress();

        // 🔹 Thử mở socket
        boolean success = RdxSocketManager.startServer(address);

        if (success) {
            unit.setStarted(true);
            XPersistence.getManager().merge(unit);
            XPersistence.commit();
            addMessage("Unit started and listening on " + address);
        } else {
            addError("Failed to start socket on " + address);
        }

        getView().refresh();
    }
}
