-- =====================================================
-- END OF DAY AND BATCH PROCESSING PROCEDURES
-- =====================================================

/* =====================================================
   PROCEDURE: pr_end_of_day
   PURPOSE: End of day processing for all accounts
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_end_of_day(
    p_process_date  IN DATE DEFAULT NULL,
    p_batch_size    IN NUMBER DEFAULT 500,
    p_result        OUT VARCHAR2,
    p_log           OUT CLOB
) AS
    v_process_date  DATE;
    v_processed_cnt NUMBER := 0;
    v_error_cnt     NUMBER := 0;
    v_start_time    TIMESTAMP;
    v_end_time      TIMESTAMP;
    
    v_log_buffer    VARCHAR2(32000);
    v_step          VARCHAR2(100);
    
    CURSOR cur_accounts IS
        SELECT ID, NUMBER_, BALANCE, AVAILABLEBALANCE, LEGERBALANCE,
               DEBITHOLD, CREDITHOLD
          FROM SHADOW_ACCOUNT
         WHERE STATUS IN ('O', 'A')  -- Open/Active only
         ORDER BY ID;
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    v_start_time := SYSTIMESTAMP;
    
    v_process_date := NVL(p_process_date, TRUNC(SYSDATE));
    
    v_step := 'INIT';
    log_message('==================================================');
    log_message('        END OF DAY PROCESSING');
    log_message('==================================================');
    log_message('Process Date: ' || TO_CHAR(v_process_date, 'YYYY-MM-DD'));
    log_message('Batch Size: ' || p_batch_size);
    log_message('Start Time: ' || TO_CHAR(v_start_time, 'YYYY-MM-DD HH24:MI:SS.FF3'));
    log_message('');
    
    /* ============ STEP 1: EXPIRE OLD HOLDS ============ */
    v_step := 'EXPIRE_HOLDS';
    log_message('Step 1: Expiring old authorization holds...');
    
    DECLARE
        v_expire_result VARCHAR2(250);
        v_expire_log    CLOB;
    BEGIN
        pr_expire_holds(
            p_expiry_days => 30,
            p_batch_size => p_batch_size,
            p_result => v_expire_result,
            p_log => v_expire_log
        );
        
        log_message('Hold expiry result: ' || v_expire_result);
        DBMS_LOB.FREETEMPORARY(v_expire_log);
    EXCEPTION
        WHEN OTHERS THEN
            log_message('ERROR in hold expiry: ' || SQLERRM);
            v_error_cnt := v_error_cnt + 1;
    END;
    
    /* ============ STEP 2: BALANCE RECONCILIATION ============ */
    v_step := 'RECONCILE';
    log_message('');
    log_message('Step 2: Reconciling account balances...');
    
    FOR acct_rec IN cur_accounts LOOP
        BEGIN
            SAVEPOINT sp_account;
            
            DECLARE
                v_recon_result VARCHAR2(250);
                v_recon_log    CLOB;
            BEGIN
                pr_reconcile_account_balance(
                    p_account_id => acct_rec.ID,
                    p_result => v_recon_result,
                    p_log => v_recon_log
                );
                
                IF v_recon_result != '00001' THEN
                    log_message('WARNING: Account ' || acct_rec.NUMBER_ || 
                               ' reconciliation failed: ' || v_recon_result);
                    v_error_cnt := v_error_cnt + 1;
                END IF;
                
                DBMS_LOB.FREETEMPORARY(v_recon_log);
            END;
            
            v_processed_cnt := v_processed_cnt + 1;
            
            -- Commit every batch
            IF MOD(v_processed_cnt, p_batch_size) = 0 THEN
                COMMIT;
                log_message('Processed ' || v_processed_cnt || ' accounts...');
            END IF;
            
        EXCEPTION
            WHEN OTHERS THEN
                ROLLBACK TO sp_account;
                log_message('ERROR processing account ' || acct_rec.NUMBER_ || 
                           ': ' || SQLERRM);
                v_error_cnt := v_error_cnt + 1;
        END;
    END LOOP;
    
    COMMIT;
    
    /* ============ STEP 3: CALCULATE DAILY BALANCES ============ */
    v_step := 'DAILY_BALANCES';
    log_message('');
    log_message('Step 3: Recording daily balances...');
    
    BEGIN
        -- Store daily balance snapshot (if you have a balance history table)
        -- This is optional depending on your schema
        NULL;  -- Implement if needed
    EXCEPTION
        WHEN OTHERS THEN
            log_message('ERROR in daily balance recording: ' || SQLERRM);
            v_error_cnt := v_error_cnt + 1;
    END;
    
    /* ============ STEP 4: ARCHIVE OLD TRANSACTIONS ============ */
    v_step := 'ARCHIVE';
    log_message('');
    log_message('Step 4: Archiving old transactions...');
    
    BEGIN
        -- Archive transactions older than retention period
        -- This is a placeholder - implement based on your archival strategy
        DECLARE
            v_archive_date DATE;
            v_archived_cnt NUMBER;
        BEGIN
            v_archive_date := v_process_date - 365;  -- 1 year retention
            
            -- Count transactions to archive
            SELECT COUNT(*) INTO v_archived_cnt
              FROM SHADOW_TRAN
             WHERE OPERDAY < v_archive_date
               AND LIFEPHASE IN ('COMPLETED', 'DECLINED');
            
            log_message('Transactions eligible for archival: ' || v_archived_cnt);
            
            -- TODO: Implement actual archival logic
            -- This typically involves moving to archive tables
        END;
    EXCEPTION
        WHEN OTHERS THEN
            log_message('ERROR in archival: ' || SQLERRM);
            v_error_cnt := v_error_cnt + 1;
    END;
    
    /* ============ STEP 5: GENERATE REPORTS ============ */
    v_step := 'REPORTS';
    log_message('');
    log_message('Step 5: Generating daily reports...');
    
    BEGIN
        -- Generate summary reports
        DECLARE
            v_total_debit   NUMBER;
            v_total_credit  NUMBER;
            v_total_holds   NUMBER;
            v_total_reversals NUMBER;
        BEGIN
            -- Transaction volumes
            SELECT 
                NVL(SUM(CASE WHEN SIGN = -1 THEN AMT ELSE 0 END), 0),
                NVL(SUM(CASE WHEN SIGN = 1 THEN AMT ELSE 0 END), 0),
                COUNT(*)
              INTO v_total_debit, v_total_credit, v_total_holds
              FROM SHADOW_POSTING
             WHERE OPERDAY = v_process_date;
            
            SELECT COUNT(*) INTO v_total_reversals
              FROM SHADOW_TRAN
             WHERE OPERDAY = v_process_date
               AND ISREVERSAL = 1;
            
            log_message('Daily Summary:');
            log_message('  Total Debits: ' || v_total_debit);
            log_message('  Total Credits: ' || v_total_credit);
            log_message('  Total Postings: ' || v_total_holds);
            log_message('  Total Reversals: ' || v_total_reversals);
        END;
    EXCEPTION
        WHEN OTHERS THEN
            log_message('ERROR generating reports: ' || SQLERRM);
            v_error_cnt := v_error_cnt + 1;
    END;
    
    /* ============ FINALIZE ============ */
    v_end_time := SYSTIMESTAMP;
    
    log_message('');
    log_message('==================================================');
    log_message('     END OF DAY PROCESSING COMPLETED');
    log_message('==================================================');
    log_message('Accounts Processed: ' || v_processed_cnt);
    log_message('Errors Encountered: ' || v_error_cnt);
    log_message('End Time: ' || TO_CHAR(v_end_time, 'YYYY-MM-DD HH24:MI:SS.FF3'));
    log_message('Duration: ' || 
                ROUND(EXTRACT(SECOND FROM (v_end_time - v_start_time)), 2) || ' seconds');
    
    IF v_error_cnt = 0 THEN
        p_result := '00001';
    ELSE
        p_result := '00096';
    END IF;
    
EXCEPTION
    WHEN OTHERS THEN
        log_message('FATAL ERROR: ' || SQLERRM);
        log_message('Error Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        p_result := '00096';
        COMMIT;
END pr_end_of_day;
/

/* =====================================================
   PROCEDURE: pr_batch_settlement
   PURPOSE: Settle all pending authorization holds
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_batch_settlement(
    p_settlement_date IN DATE DEFAULT NULL,
    p_batch_size      IN NUMBER DEFAULT 100,
    p_result          OUT VARCHAR2,
    p_log             OUT CLOB
) AS
    v_settlement_date DATE;
    v_settled_cnt     NUMBER := 0;
    v_error_cnt       NUMBER := 0;
    
    v_log_buffer      VARCHAR2(32000);
    v_step            VARCHAR2(100);
    
    CURSOR cur_pending_auth IS
        SELECT H.ID AS HOLD_ID, 
               H.AMT AS HOLD_AMT,
               H.ACCOUNTID,
               H.CREATINGTRANID,
               T.CUSTAMT,
               T.CUSTCCY
          FROM SHADOW_HOLD H
          JOIN SHADOW_TRAN T ON H.CREATINGTRANID = T.ID
         WHERE H.STATUS = 1  -- Active
           AND H.KIND LIKE 'HOLD_%'
           AND H.CREATEDAY < v_settlement_date
           AND T.LIFEPHASE = 'COMPLETED'
         ORDER BY H.CREATETIME
         FETCH FIRST p_batch_size ROWS ONLY;
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    
    v_settlement_date := NVL(p_settlement_date, TRUNC(SYSDATE));
    
    v_step := 'INIT';
    log_message('=== BATCH SETTLEMENT ===');
    log_message('Settlement Date: ' || TO_CHAR(v_settlement_date, 'YYYY-MM-DD'));
    
    /* ============ SETTLE HOLDS ============ */
    v_step := 'SETTLE';
    
    FOR auth_rec IN cur_pending_auth LOOP
        BEGIN
            SAVEPOINT sp_settlement;
            
            DECLARE
                v_settle_tran_id NUMBER;
                v_settle_result  VARCHAR2(250);
                v_settle_log     CLOB;
            BEGIN
                -- Create settlement transaction
                v_settle_tran_id := SEQ_SHADOW_TRAN.NEXTVAL;
                
                INSERT INTO SHADOW_TRAN (
                    ID, INSTID, REGTIME, KIND, CATEGORYCODE,
                    CUSTAMT, CUSTCCY, RESULT, LIFEPHASE
                ) VALUES (
                    v_settle_tran_id, NULL, SYSDATE, 'SETTLEMENT', 'AUTO_SETTLE',
                    auth_rec.HOLD_AMT, auth_rec.CUSTCCY, 'PENDING', 'PROCESSING'
                );
                
                -- Complete the hold
                pr_complete_hold(
                    p_hold_id => auth_rec.HOLD_ID,
                    p_final_amt => auth_rec.HOLD_AMT,  -- Settle at full amount
                    p_tran_id => v_settle_tran_id,
                    p_result => v_settle_result,
                    p_log => v_settle_log
                );
                
                IF v_settle_result = '00001' THEN
                    v_settled_cnt := v_settled_cnt + 1;
                    log_message('Settled Hold ' || auth_rec.HOLD_ID || 
                               ' for amount ' || auth_rec.HOLD_AMT);
                ELSE
                    v_error_cnt := v_error_cnt + 1;
                    log_message('ERROR settling Hold ' || auth_rec.HOLD_ID || 
                               ': ' || v_settle_result);
                END IF;
                
                DBMS_LOB.FREETEMPORARY(v_settle_log);
                
                IF MOD(v_settled_cnt, 10) = 0 THEN
                    COMMIT;
                    log_message('Settled ' || v_settled_cnt || ' holds...');
                END IF;
                
            END;
            
        EXCEPTION
            WHEN OTHERS THEN
                ROLLBACK TO sp_settlement;
                v_error_cnt := v_error_cnt + 1;
                log_message('ERROR settling hold ' || auth_rec.HOLD_ID || 
                           ': ' || SQLERRM);
        END;
    END LOOP;
    
    COMMIT;
    
    log_message('');
    log_message('=== SETTLEMENT COMPLETED ===');
    log_message('Holds Settled: ' || v_settled_cnt);
    log_message('Errors: ' || v_error_cnt);
    
    IF v_error_cnt = 0 THEN
        p_result := '00001';
    ELSE
        p_result := '00096';
    END IF;
    
EXCEPTION
    WHEN OTHERS THEN
        log_message('FATAL ERROR: ' || SQLERRM);
        p_result := '00096';
        COMMIT;
END pr_batch_settlement;
/

/* =====================================================
   PROCEDURE: pr_cleanup_old_data
   PURPOSE: Clean up old transaction data
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_cleanup_old_data(
    p_retention_days IN NUMBER DEFAULT 365,
    p_batch_size     IN NUMBER DEFAULT 1000,
    p_result         OUT VARCHAR2,
    p_log            OUT CLOB
) AS
    v_cutoff_date   DATE;
    v_deleted_cnt   NUMBER := 0;
    
    v_log_buffer    VARCHAR2(32000);
    v_step          VARCHAR2(100);
    
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    
    v_cutoff_date := TRUNC(SYSDATE) - p_retention_days;
    
    v_step := 'INIT';
    log_message('=== DATA CLEANUP ===');
    log_message('Retention Days: ' || p_retention_days);
    log_message('Cutoff Date: ' || TO_CHAR(v_cutoff_date, 'YYYY-MM-DD'));
    
    /* ============ CLEANUP COMPLETED TRANSACTIONS ============ */
    v_step := 'CLEANUP_TRAN';
    log_message('');
    log_message('Cleaning up old transactions...');
    
    LOOP
        DELETE FROM SHADOW_TRAN
         WHERE OPERDAY < v_cutoff_date
           AND LIFEPHASE IN ('COMPLETED', 'DECLINED')
           AND ROWNUM <= p_batch_size;
        
        v_deleted_cnt := SQL%ROWCOUNT;
        
        EXIT WHEN v_deleted_cnt = 0;
        
        log_message('Deleted ' || v_deleted_cnt || ' transaction records');
        COMMIT;
    END LOOP;
    
    /* ============ CLEANUP OLD HOLDS ============ */
    v_step := 'CLEANUP_HOLDS';
    log_message('');
    log_message('Cleaning up old holds...');
    
    v_deleted_cnt := 0;
    
    LOOP
        DELETE FROM SHADOW_HOLD
         WHERE CLOSEDAY < v_cutoff_date
           AND STATUS IN (3, 4)  -- Closed or Expired
           AND ROWNUM <= p_batch_size;
        
        v_deleted_cnt := SQL%ROWCOUNT;
        
        EXIT WHEN v_deleted_cnt = 0;
        
        log_message('Deleted ' || v_deleted_cnt || ' hold records');
        COMMIT;
    END LOOP;
    
    /* ============ CLEANUP OLD POSTINGS ============ */
    v_step := 'CLEANUP_POSTINGS';
    log_message('');
    log_message('Cleaning up old postings...');
    
    v_deleted_cnt := 0;
    
    LOOP
        DELETE FROM SHADOW_POSTING
         WHERE OPERDAY < v_cutoff_date
           AND ROWNUM <= p_batch_size;
        
        v_deleted_cnt := SQL%ROWCOUNT;
        
        EXIT WHEN v_deleted_cnt = 0;
        
        log_message('Deleted ' || v_deleted_cnt || ' posting records');
        COMMIT;
    END LOOP;
    
    log_message('');
    log_message('=== CLEANUP COMPLETED ===');
    
    p_result := '00001';
    
EXCEPTION
    WHEN OTHERS THEN
        log_message('ERROR: ' || SQLERRM);
        p_result := '00096';
        COMMIT;
END pr_cleanup_old_data;
/

/* =====================================================
   PROCEDURE: pr_generate_daily_report
   PURPOSE: Generate comprehensive daily report
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_generate_daily_report(
    p_report_date   IN DATE DEFAULT NULL,
    p_report        OUT SYS_REFCURSOR,
    p_result        OUT VARCHAR2
) AS
    v_report_date DATE;
BEGIN
    v_report_date := NVL(p_report_date, TRUNC(SYSDATE) - 1);
    
    OPEN p_report FOR
        WITH daily_stats AS (
            SELECT 
                COUNT(*) AS total_transactions,
                SUM(CASE WHEN RESULT = '00001' THEN 1 ELSE 0 END) AS approved_count,
                SUM(CASE WHEN LIFEPHASE = 'DECLINED' THEN 1 ELSE 0 END) AS declined_count,
                SUM(CASE WHEN LIFEPHASE = 'ERROR' THEN 1 ELSE 0 END) AS error_count,
                SUM(CASE WHEN ISREVERSAL = 1 THEN 1 ELSE 0 END) AS reversal_count,
                AVG(DURATION) AS avg_duration,
                MAX(DURATION) AS max_duration
            FROM SHADOW_TRAN
            WHERE OPERDAY = v_report_date
        ),
        amount_stats AS (
            SELECT
                SUM(CASE WHEN SIGN = -1 THEN AMT ELSE 0 END) AS total_debits,
                SUM(CASE WHEN SIGN = 1 THEN AMT ELSE 0 END) AS total_credits,
                COUNT(DISTINCT ACCOUNTID) AS accounts_affected
            FROM SHADOW_POSTING
            WHERE OPERDAY = v_report_date
        )
        SELECT 
            v_report_date AS report_date,
            ds.total_transactions,
            ds.approved_count,
            ds.declined_count,
            ds.error_count,
            ds.reversal_count,
            ROUND(ds.avg_duration, 2) AS avg_duration_ms,
            ds.max_duration AS max_duration_ms,
            ams.total_debits,
            ams.total_credits,
            ams.accounts_affected
        FROM daily_stats ds
        CROSS JOIN amount_stats ams;
    
    p_result := '00001';
    
EXCEPTION
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_generate_daily_report;
/