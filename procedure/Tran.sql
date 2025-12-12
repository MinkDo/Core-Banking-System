CREATE OR REPLACE PROCEDURE pr_process_transaction(
    p_mti        IN NUMBER,
    p_tran_id    IN NUMBER,
    p_proc_code  IN VARCHAR2,
    p_acct_from  IN VARCHAR2,
    p_acct_to    IN VARCHAR2 DEFAULT NULL,
    p_tran_amt   IN NUMBER,
    p_ccy        IN NUMBER DEFAULT 704,
    p_request    IN VARCHAR2 DEFAULT NULL,
    p_response   IN VARCHAR2 DEFAULT NULL,
    p_result     OUT VARCHAR2,
    p_log        OUT CLOB
) AS
    /* =====================
       VARIABLE DECLARATION
       ===================== */
    v_from_id        SHADOW_ACCOUNT.ID%TYPE;
    v_to_id          SHADOW_ACCOUNT.ID%TYPE;
    v_from_instid    SHADOW_ACCOUNT.INSTID%TYPE;
    v_from_ccy       SHADOW_ACCOUNT.CCY%TYPE;
    v_from_status    SHADOW_ACCOUNT.STATUS%TYPE;
    v_from_balance   SHADOW_ACCOUNT.BALANCE%TYPE;
    v_from_avail     SHADOW_ACCOUNT.AVAILABLEBALANCE%TYPE;
    v_from_debit_hold SHADOW_ACCOUNT.DEBITHOLD%TYPE;
    v_from_credit_hold SHADOW_ACCOUNT.CREDITHOLD%TYPE;

    v_to_ccy         SHADOW_ACCOUNT.CCY%TYPE;
    v_to_status      SHADOW_ACCOUNT.STATUS%TYPE;

    v_hold_id        NUMBER;
    v_holdact_seq    NUMBER;
    v_posting_id     NUMBER;
    v_entry_seq      NUMBER;
    v_entrypart_seq  NUMBER;

    v_sign_from      NUMBER;
    v_sign_to        NUMBER;

    v_log_buffer     VARCHAR2(32000);
    v_error_msg      VARCHAR2(4000);
    v_step           VARCHAR2(100);
    v_existing_result VARCHAR2(250);

    /* ============ EXCEPTIONS ============ */
    e_invalid_amount     EXCEPTION;
    e_insufficient_funds EXCEPTION;
    e_account_not_found  EXCEPTION;
    e_account_closed     EXCEPTION;
    e_currency_mismatch  EXCEPTION;
    e_duplicate_tran     EXCEPTION;
    e_invalid_mti        EXCEPTION;
    e_same_account       EXCEPTION;
    e_lock_timeout       EXCEPTION;

    PRAGMA EXCEPTION_INIT(e_account_not_found, -20001);
    PRAGMA EXCEPTION_INIT(e_lock_timeout, -54);

    /* ============ HELPER PROCEDURE ============ */
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;

BEGIN
    /* =======================
       INIT LOG & SAVEPOINT
       ======================= */
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    SAVEPOINT sp_transaction;
    
    v_step := 'INIT';
    log_message('=== START TRANSACTION PROCESSING ===');
    log_message('TranID=' || p_tran_id || ', MTI=' || p_mti || 
                ', ProcCode=' || p_proc_code || ', Amount=' || p_tran_amt);

    /* =====================
       INPUT VALIDATION
       ===================== */
    v_step := 'VALIDATE';
    log_message('Validating input parameters...');

    -- Validate amount
    IF p_tran_amt IS NULL OR p_tran_amt <= 0 THEN
        log_message('ERROR: Invalid amount - ' || NVL(TO_CHAR(p_tran_amt), 'NULL'));
        p_result := '00059'; -- Invalid amount
        RAISE e_invalid_amount;
    END IF;

    -- Validate account from
    IF p_acct_from IS NULL THEN
        log_message('ERROR: Source account is null');
        p_result := '00056'; -- Invalid account
        RAISE e_account_not_found;
    END IF;

    -- Validate MTI
    IF p_mti NOT IN (100, 120, 200, 220, 400, 420) THEN
        log_message('ERROR: Unsupported MTI - ' || p_mti);
        p_result := '00082'; -- Unsupported transaction
        RAISE e_invalid_mti;
    END IF;

    -- Validate same account for transfer
    IF p_acct_to IS NOT NULL AND p_acct_from = p_acct_to THEN
        log_message('ERROR: Source and destination accounts are the same');
        p_result := '00056'; -- Invalid account
        RAISE e_same_account;
    END IF;

    log_message('Input validation passed');

    /* =====================
       CHECK IDEMPOTENCY
       ===================== */
    v_step := 'IDEMPOTENCY';
    log_message('Checking for duplicate transaction...');
    
    BEGIN
        SELECT MAX(RESULT) INTO v_existing_result
          FROM SHADOW_TRAN
         WHERE ID = p_tran_id
           AND RESULT IN ('00001', 'APPROVED', 'COMPLETED');
        
        IF v_existing_result IS NOT NULL THEN
            log_message('WARNING: Transaction already processed with result: ' || v_existing_result);
            p_result := v_existing_result;
            RETURN;
        END IF;
        
        log_message('No duplicate found, proceeding...');
        
    EXCEPTION
        WHEN OTHERS THEN
            log_message('Error checking idempotency: ' || SQLERRM);
            NULL;
    END;

    /* =====================
       INSERT/UPDATE SHADOW_TRAN
       ===================== */
    v_step := 'SHADOW_TRAN';
    log_message('Recording transaction in SHADOW_TRAN...');
    
    BEGIN
        INSERT INTO SHADOW_TRAN (
            ID, INSTID, REGTIME, KIND, CATEGORYCODE, CUSTCARDPAN,
            CUSTAMT, CUSTCCY, RESULT, REQUESTSTR, REQUESTLOB,
            LIFEPHASE, OPERDAY
        ) VALUES (
            p_tran_id, NULL, SYSDATE, p_proc_code, p_proc_code,
            p_acct_from, p_tran_amt, p_ccy, 'PENDING', 
            SUBSTR(p_request, 1, 4000),
            CASE WHEN LENGTH(p_request) > 4000 THEN p_request END,
            'PROCESSING', TRUNC(SYSDATE)
        );
        log_message('SHADOW_TRAN record inserted');
    EXCEPTION
        WHEN DUP_VAL_ON_INDEX THEN
            UPDATE SHADOW_TRAN
               SET REGTIME = SYSDATE,
                   REQUESTSTR = SUBSTR(p_request, 1, 4000),
                   REQUESTLOB = CASE WHEN LENGTH(p_request) > 4000 THEN p_request END,
                   LIFEPHASE = 'PROCESSING'
             WHERE ID = p_tran_id;
            log_message('SHADOW_TRAN record updated');
    END;

    /* =====================
       LOCK & VALIDATE FROM ACCOUNT
       ===================== */
    v_step := 'LOCK_FROM';
    log_message('Locking source account: ' || p_acct_from);
    
    BEGIN
        SELECT ID, INSTID, CCY, STATUS, 
               NVL(BALANCE, 0), 
               NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)),
               NVL(DEBITHOLD, 0),
               NVL(CREDITHOLD, 0)
          INTO v_from_id, v_from_instid, v_from_ccy, v_from_status,
               v_from_balance, v_from_avail,
               v_from_debit_hold, v_from_credit_hold
          FROM SHADOW_ACCOUNT
         WHERE NUMBER_ = p_acct_from
           FOR UPDATE NOWAIT;
           
        log_message('Source account locked - ID=' || v_from_id || 
                   ', Balance=' || v_from_balance || 
                   ', Available=' || v_from_avail ||
                   ', Status=' || v_from_status);
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            log_message('ERROR: Source account not found');
            p_result := '00056';
            RAISE e_account_not_found;
        WHEN e_lock_timeout THEN
            log_message('ERROR: Timeout locking source account');
            p_result := '00091';
            RAISE;
    END;

    -- Validate account status
    IF v_from_status NOT IN ('O', 'A') THEN -- Open/Active
        log_message('ERROR: Source account is closed/inactive - Status=' || v_from_status);
        p_result := '00057'; -- Closed account
        RAISE e_account_closed;
    END IF;

    -- Validate currency
    IF v_from_ccy != p_ccy THEN
        log_message('ERROR: Currency mismatch - Account CCY=' || v_from_ccy || 
                   ', Transaction CCY=' || p_ccy);
        p_result := '00058'; -- Currency error
        RAISE e_currency_mismatch;
    END IF;

    /* =====================
       LOCK & VALIDATE TO ACCOUNT (IF EXISTS)
       ===================== */
    IF p_acct_to IS NOT NULL THEN
        v_step := 'LOCK_TO';
        log_message('Locking destination account: ' || p_acct_to);
        
        BEGIN
            SELECT ID, CCY, STATUS
              INTO v_to_id, v_to_ccy, v_to_status
              FROM SHADOW_ACCOUNT
             WHERE NUMBER_ = p_acct_to
               FOR UPDATE NOWAIT;
               
            log_message('Destination account locked - ID=' || v_to_id);
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                log_message('ERROR: Destination account not found');
                p_result := '00056';
                RAISE e_account_not_found;
            WHEN e_lock_timeout THEN
                log_message('ERROR: Timeout locking destination account');
                p_result := '00091';
                RAISE;
        END;

        -- Validate destination account status
        IF v_to_status NOT IN ('O', 'A') THEN
            log_message('ERROR: Destination account is closed/inactive');
            p_result := '00057';
            RAISE e_account_closed;
        END IF;

        -- Validate currency match
        IF v_to_ccy != p_ccy THEN
            log_message('ERROR: Destination currency mismatch');
            p_result := '00058';
            RAISE e_currency_mismatch;
        END IF;
    END IF;

    /* =====================
       DETERMINE SIGN BASED ON PROC CODE
       ===================== */
    v_step := 'SIGN_CALC';
    IF p_proc_code IN ('010', '110', '132') THEN -- Purchase/withdrawal
        v_sign_from := -1;  -- Debit from source
        v_sign_to := 1;     -- Credit to destination
        log_message('Sign: Debit from source, Credit to destination');
    ELSIF p_proc_code IN ('020', '133') THEN -- Deposit/credit
        v_sign_from := 1;   -- Credit to source
        v_sign_to := NULL;
        log_message('Sign: Credit to source');
    ELSE -- Default transfer
        v_sign_from := -1;
        v_sign_to := 1;
        log_message('Sign: Default transfer');
    END IF;

    /* =====================
       PROCESS BY MTI
       ===================== */

    /* ===== AUTHORIZATION: 100 / 120 ===== */
    IF p_mti IN (100, 120) THEN
        v_step := 'AUTH_HOLD';
        log_message('Processing Authorization - Creating hold');

        -- Check available balance for debit
        IF v_sign_from = -1 THEN
            IF v_from_avail < p_tran_amt THEN
                log_message('ERROR: Insufficient funds - Available=' || v_from_avail || 
                           ', Required=' || p_tran_amt);
                p_result := '00059';
                RAISE e_insufficient_funds;
            END IF;
        END IF;

        -- Generate hold ID
        v_hold_id := SEQ_SHADOW_HOLD.NEXTVAL;
        log_message('Hold ID=' || v_hold_id);

        -- Create hold record
        INSERT INTO SHADOW_HOLD (
            ID, INSTID, ACCOUNTID, KIND, SIGN, AMT, STATUS,
            CREATINGTRANID, CREATETIME, CREATEDAY, 
            INFO, DESCRIPTION, RID
        ) VALUES (
            v_hold_id, v_from_instid, v_from_id, 
            'HOLD_' || p_proc_code || '_MTI' || p_mti,
            v_sign_from, p_tran_amt, 1, -- Status 1 = Active
            p_tran_id, SYSDATE, TRUNC(SYSDATE), 
            SUBSTR(p_request, 1, 4000), 
            'Authorization Hold',
            'TRAN_' || p_tran_id
        );
        log_message('SHADOW_HOLD record created');

        -- Create hold action record
        v_holdact_seq := SEQ_SHADOW_HOLDACTION.NEXTVAL;
        
        INSERT INTO SHADOW_HOLDACTION (
            TRANID, SEQ, HOLDID, ACTION, AMTDELTA, OPERDAY,
            CATEGORYCODE
        ) VALUES (
            p_tran_id, v_holdact_seq, v_hold_id, 
            1, -- Action 1 = Create
            p_tran_amt, TRUNC(SYSDATE), p_proc_code
        );
        log_message('SHADOW_HOLDACTION record created - Seq=' || v_holdact_seq);

        -- Update available balance for debit hold
        IF v_sign_from = -1 THEN
            UPDATE SHADOW_ACCOUNT
               SET AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) - p_tran_amt,
                   DEBITHOLD = NVL(DEBITHOLD, 0) + p_tran_amt
             WHERE ID = v_from_id;
            log_message('Available balance decreased by ' || p_tran_amt);
        ELSE
            -- Credit hold
            UPDATE SHADOW_ACCOUNT
               SET CREDITHOLD = NVL(CREDITHOLD, 0) + p_tran_amt
             WHERE ID = v_from_id;
            log_message('Credit hold increased by ' || p_tran_amt);
        END IF;

        p_result := '00001'; -- Approved
        log_message('Authorization approved');

    /* ===== FINANCIAL: 200 / 220 ===== */
    ELSIF p_mti IN (200, 220) THEN
        v_step := 'FINANCIAL';
        log_message('Processing Financial transaction - Creating posting');

        -- Check balance for debit (use actual balance, not available)
        IF v_sign_from = -1 THEN
            IF v_from_balance < p_tran_amt THEN
                log_message('ERROR: Insufficient balance - Balance=' || v_from_balance || 
                           ', Required=' || p_tran_amt);
                p_result := '00059';
                RAISE e_insufficient_funds;
            END IF;
        END IF;

        -- Generate IDs
        v_posting_id := SEQ_SHADOW_POSTING.NEXTVAL;
        v_entry_seq  := SEQ_SHADOW_ENTRY.NEXTVAL;
        
        log_message('Posting ID=' || v_posting_id || ', Entry Seq=' || v_entry_seq);

        -- Create entry record
        INSERT INTO SHADOW_ENTRY (
            TRANID, SEQ, INSTID, OPERDAY, KIND, CATEGORYCODE, INFO
        ) VALUES (
            p_tran_id, v_entry_seq, v_from_instid, TRUNC(SYSDATE),
            'POSTING', p_proc_code, SUBSTR(p_request, 1, 4000)
        );
        log_message('SHADOW_ENTRY record created');

        /* --- Entry Part FROM --- */
        v_entrypart_seq := SEQ_SHADOW_ENTRYPART.NEXTVAL;
        log_message('Creating FROM entry part - Seq=' || v_entrypart_seq);

        INSERT INTO SHADOW_ENTRYPART (
            TRANID, ENTRYSEQ, SEQ, ACCOUNTID, SIGN, AMT, CCY, 
            ACCTAMT, POSTINGID, ACCTCONVRATE
        ) VALUES (
            p_tran_id, v_entry_seq, v_entrypart_seq, v_from_id,
            v_sign_from, p_tran_amt, p_ccy, p_tran_amt, v_posting_id, 1
        );

        -- Create posting record for FROM account
        INSERT INTO SHADOW_POSTING (
            ID, INSTID, ACCOUNTID, OPERDAY, TRANID, ENTRYSEQ, 
            ENTRYPARTSEQ, ENTRYKIND, SIGN, AMT, POSTINGSEQ
        ) VALUES (
            v_posting_id, v_from_instid, v_from_id, TRUNC(SYSDATE),
            p_tran_id, v_entry_seq, v_entrypart_seq, 'POSTING',
            v_sign_from, p_tran_amt, v_posting_id
        );
        log_message('SHADOW_POSTING record created for FROM account');

        -- Update FROM account balances
        UPDATE SHADOW_ACCOUNT
           SET BALANCE = NVL(BALANCE, 0) + (v_sign_from * p_tran_amt),
               LEGERBALANCE = NVL(LEGERBALANCE, NVL(BALANCE, 0)) + (v_sign_from * p_tran_amt),
               AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + (v_sign_from * p_tran_amt),
               LASTPOSTINGSEQ = v_posting_id,
               MAXPOSTDAY = TRUNC(SYSDATE)
         WHERE ID = v_from_id;
         
        log_message('FROM account balances updated - Delta=' || (v_sign_from * p_tran_amt));

        /* --- Entry Part TO (if exists) --- */
        IF p_acct_to IS NOT NULL THEN
            v_entrypart_seq := SEQ_SHADOW_ENTRYPART.NEXTVAL;
            log_message('Creating TO entry part - Seq=' || v_entrypart_seq);

            INSERT INTO SHADOW_ENTRYPART (
                TRANID, ENTRYSEQ, SEQ, ACCOUNTID, SIGN, AMT, CCY, 
                ACCTAMT, POSTINGID, ACCTCONVRATE
            ) VALUES (
                p_tran_id, v_entry_seq, v_entrypart_seq, v_to_id,
                -v_sign_from, p_tran_amt, p_ccy, p_tran_amt, v_posting_id, 1
            );

            -- Create posting record for TO account
            v_posting_id := SEQ_SHADOW_POSTING.NEXTVAL;
            
            INSERT INTO SHADOW_POSTING (
                ID, INSTID, ACCOUNTID, OPERDAY, TRANID, ENTRYSEQ, 
                ENTRYPARTSEQ, ENTRYKIND, SIGN, AMT, POSTINGSEQ
            ) VALUES (
                v_posting_id, v_from_instid, v_to_id, TRUNC(SYSDATE),
                p_tran_id, v_entry_seq, v_entrypart_seq, 'POSTING',
                -v_sign_from, p_tran_amt, v_posting_id
            );
            log_message('SHADOW_POSTING record created for TO account');

            -- Update TO account balances
            UPDATE SHADOW_ACCOUNT
               SET BALANCE = NVL(BALANCE, 0) + (-v_sign_from * p_tran_amt),
                   LEGERBALANCE = NVL(LEGERBALANCE, NVL(BALANCE, 0)) + (-v_sign_from * p_tran_amt),
                   AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + (-v_sign_from * p_tran_amt),
                   LASTPOSTINGSEQ = v_posting_id,
                   MAXPOSTDAY = TRUNC(SYSDATE)
             WHERE ID = v_to_id;
             
            log_message('TO account balances updated - Delta=' || (-v_sign_from * p_tran_amt));
        END IF;

        p_result := '00001'; -- Approved
        log_message('Financial transaction completed successfully');

    /* ===== REVERSAL: 400 / 420 ===== */
    ELSIF p_mti IN (400, 420) THEN
        v_step := 'REVERSAL';
        log_message('Processing Reversal transaction');
        
        DECLARE
            v_reversal_log CLOB;
            v_reversal_result VARCHAR2(250);
        BEGIN
            -- Call reversal procedure
            pr_reverse_transaction(
                p_reversal_tran_id => p_tran_id,
                p_log => v_reversal_log
            );
            
            -- Append reversal log to main log
            IF v_reversal_log IS NOT NULL THEN
                log_message('--- REVERSAL PROCEDURE LOG ---');
                DBMS_LOB.APPEND(p_log, v_reversal_log);
                DBMS_LOB.FREETEMPORARY(v_reversal_log);
            END IF;
            
            -- Check reversal result from SHADOW_TRAN
            -- pr_reverse_transaction has already updated SHADOW_TRAN with RESULT
            SELECT RESULT INTO v_reversal_result
              FROM SHADOW_TRAN
             WHERE ID = p_tran_id;
            
            p_result := v_reversal_result;
            
            IF v_reversal_result = '00001' THEN
                log_message('Reversal completed successfully');
            ELSIF v_reversal_result = '00012' THEN
                log_message('Reversal skipped - Original not found or already reversed');
            ELSE
                log_message('Reversal failed with result: ' || v_reversal_result);
            END IF;
            
        EXCEPTION
            WHEN OTHERS THEN
                v_error_msg := SQLERRM;
                log_message('ERROR in reversal: ' || v_error_msg);
                p_result := '00096'; -- System error
                RAISE;
        END;

    ELSE
        v_step := 'INVALID_MTI';
        log_message('ERROR: Unsupported MTI=' || p_mti);
        p_result := '00082'; -- Unsupported transaction
        RAISE e_invalid_mti;
    END IF;

    /* =====================
       FINAL UPDATE & COMMIT
       ===================== */
    v_step := 'FINALIZE';
    log_message('Finalizing transaction...');
    
    -- Only update response and duration, RESULT already set by each MTI handler
    UPDATE SHADOW_TRAN
       SET RESPONSESTR = SUBSTR(p_response, 1, 4000),
           RESPONSELOB = CASE WHEN LENGTH(p_response) > 4000 THEN p_response END,
           DURATION = ROUND((SYSDATE - REGTIME) * 86400000) -- milliseconds
     WHERE ID = p_tran_id;

    log_message('SHADOW_TRAN updated with result: ' || p_result);
    log_message('=== TRANSACTION COMPLETED SUCCESSFULLY ===');
    
    COMMIT;
    log_message('Transaction committed');

EXCEPTION
    WHEN e_insufficient_funds THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Insufficient funds');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Insufficient funds'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_account_not_found THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Account not found');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Account not found'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_account_closed THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Account closed or inactive');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Account closed or inactive'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_currency_mismatch THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Currency mismatch');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Currency mismatch'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_invalid_amount THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Invalid amount');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Invalid amount'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_same_account THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Same source and destination account');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Source and destination are the same'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_invalid_mti THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Invalid MTI');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'DECLINED',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Unsupported MTI: ' || p_mti
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN e_lock_timeout THEN
        ROLLBACK TO sp_transaction;
        log_message('ROLLBACK: Lock timeout');
        UPDATE SHADOW_TRAN 
           SET RESULT = p_result, 
               LIFEPHASE = 'ERROR',
               DECLINEPHASE = v_step,
               RESULTCOMMENT = 'Timeout acquiring account lock'
         WHERE ID = p_tran_id;
        COMMIT;

    WHEN OTHERS THEN
        ROLLBACK TO sp_transaction;
        v_error_msg := SQLERRM;
        p_result := '00096'; -- System error
        
        log_message('ROLLBACK: Unexpected error - ' || v_error_msg);
        log_message('Error Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        log_message('Error Backtrace: ' || DBMS_UTILITY.FORMAT_ERROR_BACKTRACE);
        
        UPDATE SHADOW_TRAN
           SET RESULT = p_result,
               LIFEPHASE = 'ERROR',
               DECLINEPHASE = v_step,
               RESPONSESTR = SUBSTR(v_error_msg, 1, 4000),
               RESULTCOMMENT = SUBSTR('System error at step: ' || v_step || ' - ' || v_error_msg, 1, 4000)
         WHERE ID = p_tran_id;
        COMMIT;
        
        RAISE;
END pr_process_transaction;
/