package com.yourcompany.cbs.actions;


import java.util.*;

import org.openxava.actions.*;

/**
 * Khi nhấn Save trong module Institution:
 * - Lưu dữ liệu hiện tại (theo hành vi mặc định)
 * - Nếu lưu thành công, đổi sang view "Main" và hiển thị lại bản ghi vừa tạo
 */
public class NewSaveAction extends SaveAction {

    @Override
    public void execute() throws Exception {
        super.execute();

        // Kiểm tra không có lỗi mới đổi view
        if (getErrors() == null) {
        	 // Lấy ID vừa lưu
            Object id = getView().getValue("id");
            if (id != null) {
                // Tạo map chứa khóa để nạp lại bản ghi
                Map<String, Object> key = new HashMap<>();
                key.put("id", id);

                // Quay lại view Main
                getView().setViewName("Main");

                // Nạp lại dữ liệu của record vừa lưu
                getView().setValues(key);
                getView().findObject(); // load từ DB
                getView().refresh();
        }
    }
    }
}
