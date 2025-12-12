-- =====================================================
-- HOLD MANAGEMENT PROCEDURES
-- =====================================================

/* =====================================================
   PROCEDURE: pr_release_hold
   PURPOSE: Manually release a specific hold
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_release_hold(
    p_hold_id       IN NUMBER,
    p_release_amt   IN NUMBER DEFAULT NULL,  -- NULL = full amount
    p_tran_id       IN NUMBER,
    p_result        OUT VARCHAR2,
    p_log           OUT CLOB
) AS
    v_hold_amt      NUMBER;
    v_hold_status   NUMBER;
    v_account_id    NUMBER;
    v_hold_sign     NUMBER;
    v_release_amt   NUMBER;
    
    v_log_buffer    VARCHAR2(32000);
    v_step          VARCHAR2(100);
    v_error_msg     VARCHAR2(4000);
    
    e_hold_not_found    EXCEPTION;
    e_hold_not_active   EXCEPTION;
    e_invalid_amount    EXCEPTION;
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    SAVEPOINT sp_release_hold;
    
    v_step := 'INIT';
    log_message('=== RELEASE HOLD ===');
    log_message('Hold ID=' || p_hold_id || ', TranID=' || p_tran_id);
    
    /* ============ GET HOLD DETAILS ============ */
    v_step := 'GET_HOLD';
    BEGIN
        SELECT AMT, STATUS, ACCOUNTID, SIGN
          INTO v_hold_amt, v_hold_status, v_account_id, v_hold_sign
          FROM SHADOW_HOLD
         WHERE ID = p_hold_id
           FOR UPDATE;
           
        log_message('Hold found: Amount=' || v_hold_amt || 
                   ', Status=' || v_hold_status ||
                   ', AccountID=' || v_account_id);
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            log_message('ERROR: Hold not found');
            p_result := '00012';
            RAISE e_hold_not_found;
    END;
    
    /* ============ VALIDATE ============ */
    v_step := 'VALIDATE';
    
    IF v_hold_status != 1 THEN  -- Not active
        log_message('ERROR: Hold is not active - Status=' || v_hold_status);
        p_result := '00012';
        RAISE e_hold_not_active;
    END IF;
    
    -- Determine release amount
    v_release_amt := NVL(p_release_amt, v_hold_amt);
    
    IF v_release_amt <= 0 OR v_release_amt > v_hold_amt THEN
        log_message('ERROR: Invalid release amount=' || v_release_amt || ', Hold amount=' || v_hold_amt);
        p_result := '00059';
        RAISE e_invalid_amount;
    END IF;
    
    log_message('Releasing amount: ' || v_release_amt);
    
    /* ============ CREATE HOLD ACTION ============ */
    v_step := 'HOLD_ACTION';
    
    INSERT INTO SHADOW_HOLDACTION (
        TRANID, SEQ, HOLDID, ACTION, AMTDELTA, OPERDAY, CATEGORYCODE
    ) VALUES (
        p_tran_id,
        SEQ_SHADOW_HOLDACTION.NEXTVAL,
        p_hold_id,
        2,  -- Action 2 = Partial/Full Release
        -v_release_amt,
        TRUNC(SYSDATE),
        'MANUAL_RELEASE'
    );
    
    log_message('Hold action created');
    
    /* ============ UPDATE HOLD ============ */
    v_step := 'UPDATE_HOLD';
    
    IF v_release_amt = v_hold_amt THEN
        -- Full release
        UPDATE SHADOW_HOLD
           SET STATUS = 3,  -- Closed
               AMT = 0,
               CLOSETIME = SYSDATE,
               CLOSEDAY = TRUNC(SYSDATE)
         WHERE ID = p_hold_id;
         
        log_message('Hold fully released and closed');
    ELSE
        -- Partial release
        UPDATE SHADOW_HOLD
           SET AMT = AMT - v_release_amt
         WHERE ID = p_hold_id;
         
        log_message('Hold partially released - Remaining: ' || (v_hold_amt - v_release_amt));
    END IF;
    
    /* ============ UPDATE ACCOUNT BALANCE ============ */
    v_step := 'UPDATE_BALANCE';
    
    IF v_hold_sign = -1 THEN
        -- Debit hold - restore available balance
        UPDATE SHADOW_ACCOUNT
           SET AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + v_release_amt,
               DEBITHOLD = GREATEST(NVL(DEBITHOLD, 0) - v_release_amt, 0)
         WHERE ID = v_account_id;
         
        log_message('Available balance increased by ' || v_release_amt);
    ELSE
        -- Credit hold
        UPDATE SHADOW_ACCOUNT
           SET CREDITHOLD = GREATEST(NVL(CREDITHOLD, 0) - v_release_amt, 0)
         WHERE ID = v_account_id;
         
        log_message('Credit hold decreased by ' || v_release_amt);
    END IF;
    
    p_result := '00001';
    log_message('=== HOLD RELEASE COMPLETED ===');
    
    COMMIT;
    
EXCEPTION
    WHEN e_hold_not_found OR e_hold_not_active OR e_invalid_amount THEN
        ROLLBACK TO sp_release_hold;
        log_message('ROLLBACK: ' || SQLERRM);
        COMMIT;
        
    WHEN OTHERS THEN
        ROLLBACK TO sp_release_hold;
        v_error_msg := SQLERRM;
        p_result := '00096';
        log_message('ROLLBACK: ' || v_error_msg);
        log_message('Error Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        COMMIT;
        RAISE;
END pr_release_hold;
/

/* =====================================================
   PROCEDURE: pr_expire_holds
   PURPOSE: Expire old holds (run periodically)
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_expire_holds(
    p_expiry_days   IN NUMBER DEFAULT 30,
    p_batch_size    IN NUMBER DEFAULT 100,
    p_result        OUT VARCHAR2,
    p_log           OUT CLOB
) AS
    v_expiry_date   DATE;
    v_expired_count NUMBER := 0;
    v_batch_count   NUMBER := 0;
    
    v_log_buffer    VARCHAR2(32000);
    v_step          VARCHAR2(100);
    
    CURSOR cur_expired_holds IS
        SELECT ID, ACCOUNTID, SIGN, AMT, CREATEDAY
          FROM SHADOW_HOLD
         WHERE STATUS = 1  -- Active
           AND CREATEDAY < v_expiry_date
           AND ROWNUM <= p_batch_size
           FOR UPDATE;
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    
    v_step := 'INIT';
    log_message('=== EXPIRE HOLDS JOB ===');
    log_message('Expiry days=' || p_expiry_days || ', Batch size=' || p_batch_size);
    
    v_expiry_date := TRUNC(SYSDATE) - p_expiry_days;
    log_message('Expiring holds created before: ' || TO_CHAR(v_expiry_date, 'YYYY-MM-DD'));
    
    /* ============ PROCESS EXPIRED HOLDS ============ */
    v_step := 'PROCESS';
    
    FOR hold_rec IN cur_expired_holds LOOP
        BEGIN
            SAVEPOINT sp_hold;
            
            v_batch_count := v_batch_count + 1;
            
            -- Create system transaction for expiry
            DECLARE
                v_sys_tran_id NUMBER;
            BEGIN
                v_sys_tran_id := SEQ_SHADOW_TRAN.NEXTVAL;
                
                INSERT INTO SHADOW_TRAN (
                    ID, INSTID, REGTIME, KIND, CATEGORYCODE,
                    RESULT, LIFEPHASE
                ) VALUES (
                    v_sys_tran_id, NULL, SYSDATE, 'HOLD_EXPIRY', 'SYS_HOLD_EXPIRE',
                    '00001', 'COMPLETED'
                );
                
                -- Create hold action
                INSERT INTO SHADOW_HOLDACTION (
                    TRANID, SEQ, HOLDID, ACTION, AMTDELTA, OPERDAY, CATEGORYCODE
                ) VALUES (
                    v_sys_tran_id,
                    SEQ_SHADOW_HOLDACTION.NEXTVAL,
                    hold_rec.ID,
                    4,  -- Action 4 = Expire
                    -hold_rec.AMT,
                    TRUNC(SYSDATE),
                    'AUTO_EXPIRE'
                );
            END;
            
            -- Update hold status
            UPDATE SHADOW_HOLD
               SET STATUS = 4,  -- Expired
                   AMT = 0,
                   CLOSETIME = SYSDATE,
                   CLOSEDAY = TRUNC(SYSDATE)
             WHERE ID = hold_rec.ID;
            
            -- Update account balance
            IF hold_rec.SIGN = -1 THEN
                UPDATE SHADOW_ACCOUNT
                   SET AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + hold_rec.AMT,
                       DEBITHOLD = GREATEST(NVL(DEBITHOLD, 0) - hold_rec.AMT, 0)
                 WHERE ID = hold_rec.ACCOUNTID;
            ELSE
                UPDATE SHADOW_ACCOUNT
                   SET CREDITHOLD = GREATEST(NVL(CREDITHOLD, 0) - hold_rec.AMT, 0)
                 WHERE ID = hold_rec.ACCOUNTID;
            END IF;
            
            v_expired_count := v_expired_count + 1;
            
            IF MOD(v_batch_count, 10) = 0 THEN
                log_message('Processed ' || v_batch_count || ' holds...');
                COMMIT;
            END IF;
            
        EXCEPTION
            WHEN OTHERS THEN
                ROLLBACK TO sp_hold;
                log_message('ERROR processing hold ' || hold_rec.ID || ': ' || SQLERRM);
                -- Continue with next hold
        END;
    END LOOP;
    
    COMMIT;
    
    log_message('=== EXPIRY JOB COMPLETED ===');
    log_message('Total processed: ' || v_batch_count);
    log_message('Successfully expired: ' || v_expired_count);
    
    p_result := '00001';
    
EXCEPTION
    WHEN OTHERS THEN
        log_message('FATAL ERROR: ' || SQLERRM);
        log_message('Error Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        p_result := '00096';
        COMMIT;
        RAISE;
END pr_expire_holds;
/

/* =====================================================
   PROCEDURE: pr_complete_hold
   PURPOSE: Complete/settle an authorization hold
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_complete_hold(
    p_hold_id       IN NUMBER,
    p_final_amt     IN NUMBER,  -- Final settlement amount
    p_tran_id       IN NUMBER,
    p_result        OUT VARCHAR2,
    p_log           OUT CLOB
) AS
    v_hold_amt      NUMBER;
    v_hold_status   NUMBER;
    v_account_id    NUMBER;
    v_hold_sign     NUMBER;
    v_instid        NUMBER;
    v_ccy           NUMBER;
    v_amt_diff      NUMBER;
    
    v_posting_id    NUMBER;
    v_entry_seq     NUMBER;
    v_part_seq      NUMBER;
    
    v_log_buffer    VARCHAR2(32000);
    v_step          VARCHAR2(100);
    
    e_hold_not_found  EXCEPTION;
    e_invalid_amount  EXCEPTION;
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    SAVEPOINT sp_complete_hold;
    
    v_step := 'INIT';
    log_message('=== COMPLETE HOLD ===');
    log_message('Hold ID=' || p_hold_id || ', Final Amount=' || p_final_amt);
    
    /* ============ GET HOLD AND ACCOUNT DETAILS ============ */
    v_step := 'GET_DETAILS';
    BEGIN
        SELECT H.AMT, H.STATUS, H.ACCOUNTID, H.SIGN,
               A.INSTID, A.CCY
          INTO v_hold_amt, v_hold_status, v_account_id, v_hold_sign,
               v_instid, v_ccy
          FROM SHADOW_HOLD H
          JOIN SHADOW_ACCOUNT A ON H.ACCOUNTID = A.ID
         WHERE H.ID = p_hold_id
           FOR UPDATE OF H.ID, A.ID;
           
        log_message('Hold Amount=' || v_hold_amt || ', Final Amount=' || p_final_amt);
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            log_message('ERROR: Hold not found');
            p_result := '00012';
            RAISE e_hold_not_found;
    END;
    
    /* ============ VALIDATE ============ */
    v_step := 'VALIDATE';
    
    IF v_hold_status != 1 THEN
        log_message('ERROR: Hold is not active');
        p_result := '00012';
        RAISE e_hold_not_found;
    END IF;
    
    IF p_final_amt <= 0 THEN
        log_message('ERROR: Invalid final amount');
        p_result := '00059';
        RAISE e_invalid_amount;
    END IF;
    
    v_amt_diff := v_hold_amt - p_final_amt;
    log_message('Amount difference: ' || v_amt_diff);
    
    /* ============ CREATE POSTING ============ */
    v_step := 'CREATE_POSTING';
    
    v_posting_id := SEQ_SHADOW_POSTING.NEXTVAL;
    v_entry_seq := SEQ_SHADOW_ENTRY.NEXTVAL;
    v_part_seq := SEQ_SHADOW_ENTRYPART.NEXTVAL;
    
    -- Create entry
    INSERT INTO SHADOW_ENTRY (
        TRANID, SEQ, INSTID, OPERDAY, KIND, CATEGORYCODE, INFO
    ) VALUES (
        p_tran_id, v_entry_seq, v_instid, TRUNC(SYSDATE),
        'HOLD_COMPLETION', 'SETTLE', 'Hold ' || p_hold_id || ' settlement'
    );
    
    -- Create entry part
    INSERT INTO SHADOW_ENTRYPART (
        TRANID, ENTRYSEQ, SEQ, ACCOUNTID, SIGN, AMT, CCY,
        ACCTAMT, POSTINGID, ACCTCONVRATE
    ) VALUES (
        p_tran_id, v_entry_seq, v_part_seq, v_account_id,
        v_hold_sign, p_final_amt, v_ccy, p_final_amt, v_posting_id, 1
    );
    
    -- Create posting
    INSERT INTO SHADOW_POSTING (
        ID, INSTID, ACCOUNTID, OPERDAY, TRANID, ENTRYSEQ,
        ENTRYPARTSEQ, ENTRYKIND, SIGN, AMT, POSTINGSEQ
    ) VALUES (
        v_posting_id, v_instid, v_account_id, TRUNC(SYSDATE),
        p_tran_id, v_entry_seq, v_part_seq, 'HOLD_COMPLETION',
        v_hold_sign, p_final_amt, v_posting_id
    );
    
    log_message('Posting created ID=' || v_posting_id);
    
    /* ============ CREATE HOLD ACTION ============ */
    INSERT INTO SHADOW_HOLDACTION (
        TRANID, SEQ, HOLDID, ACTION, AMTDELTA, OPERDAY
    ) VALUES (
        p_tran_id, SEQ_SHADOW_HOLDACTION.NEXTVAL, p_hold_id,
        5,  -- Action 5 = Complete/Settle
        -v_hold_amt, TRUNC(SYSDATE)
    );
    
    -- Link hold to posting
    UPDATE SHADOW_HOLD
       SET STATUS = 2,  -- Completed
           CLOSETIME = SYSDATE,
           CLOSEDAY = TRUNC(SYSDATE),
           HELDTRANID = p_tran_id,
           HELDENTRYSEQ = v_entry_seq,
           HELDPARTSEQ = v_part_seq
     WHERE ID = p_hold_id;
    
    /* ============ UPDATE ACCOUNT BALANCES ============ */
    v_step := 'UPDATE_BALANCES';
    
    UPDATE SHADOW_ACCOUNT
       SET BALANCE = NVL(BALANCE, 0) + (v_hold_sign * p_final_amt),
           LEGERBALANCE = NVL(LEGERBALANCE, NVL(BALANCE, 0)) + (v_hold_sign * p_final_amt),
           AVAILABLEBALANCE = CASE 
               WHEN v_hold_sign = -1 THEN 
                   -- Release hold difference if final < hold
                   NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + (v_hold_sign * p_final_amt) + GREATEST(v_amt_diff, 0)
               ELSE
                   NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + (v_hold_sign * p_final_amt)
           END,
           DEBITHOLD = CASE 
               WHEN v_hold_sign = -1 THEN GREATEST(NVL(DEBITHOLD, 0) - v_hold_amt, 0)
               ELSE NVL(DEBITHOLD, 0)
           END,
           CREDITHOLD = CASE
               WHEN v_hold_sign = 1 THEN GREATEST(NVL(CREDITHOLD, 0) - v_hold_amt, 0)
               ELSE NVL(CREDITHOLD, 0)
           END,
           LASTPOSTINGSEQ = v_posting_id,
           MAXPOSTDAY = TRUNC(SYSDATE)
     WHERE ID = v_account_id;
    
    log_message('Balances updated');
    
    p_result := '00001';
    log_message('=== HOLD COMPLETION SUCCESSFUL ===');
    
    COMMIT;
    
EXCEPTION
    WHEN OTHERS THEN
        ROLLBACK TO sp_complete_hold;
        log_message('ERROR: ' || SQLERRM);
        log_message('Error Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        p_result := '00096';
        COMMIT;
        RAISE;
END pr_complete_hold;
/