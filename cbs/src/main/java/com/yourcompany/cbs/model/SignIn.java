package com.yourcompany.cbs.model;

import org.openxava.annotations.*;

import lombok.*;

/**
 * SignIn form model (not a table - just for UI)
 * ⚠️ KHÔNG phải entity thật - chỉ là form model
 */
@View(members = 
    "user;" +
    "password"
)
@Getter @Setter
public class SignIn {
    
    @Required
    @LabelFormat(LabelFormatType.SMALL)
    private String user;
    
    @Required
    @Stereotype("PASSWORD")
    @LabelFormat(LabelFormatType.SMALL)
    private String password;
}