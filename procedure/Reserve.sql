CREATE OR REPLACE PROCEDURE pr_reverse_transaction(
    p_reversal_tran_id IN NUMBER,
    p_request IN VARCHAR2,
    p_log OUT CLOB
) AS
    /* ============ VARIABLES ============ */
    v_original_tran_id  SHADOW_TRAN.ID%TYPE;
    v_original_result   SHADOW_TRAN.RESULT%TYPE;
    v_original_card     SHADOW_TRAN.CUSTCARDPAN%TYPE;
    v_original_amt      SHADOW_TRAN.CUSTAMT%TYPE;
    v_original_ccy      SHADOW_TRAN.CUSTCCY%TYPE;
    
    v_log_buffer        VARCHAR2(32000);
    v_step              VARCHAR2(100);
    v_error_msg         VARCHAR2(4000);
    
    v_start_pos         NUMBER;
    v_end_pos           NUMBER;
    v_orig_tran_str     VARCHAR2(100);
    
    /* ============ HELPER PROCEDURE ============ */
    PROCEDURE log_message(p_message IN VARCHAR2) IS
    BEGIN
        v_log_buffer := TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS.FF3') || 
                       ' [' || v_step || '] ' || p_message || CHR(10);
        DBMS_LOB.WRITEAPPEND(p_log, LENGTH(v_log_buffer), v_log_buffer);
    END log_message;
    
BEGIN
    /* ============ INIT ============ */
    DBMS_LOB.CREATETEMPORARY(p_log, TRUE);
    
    v_step := 'INIT';
    log_message('=== START REVERSAL PROCESSING ===');
    log_message('Reversal TranID=' || p_reversal_tran_id);
    
    /* ============ EXTRACT ORIGINAL TRAN ID FROM XML REQUEST ============ */
    v_step := 'PARSE_XML';
    log_message('Parsing XML request for original transaction ID...');
    log_message('Request preview: ' || SUBSTR(p_request, 1, 200));
    
    BEGIN
        -- Parse XML: <originalTranId>123456</originalTranId>
        v_start_pos := INSTR(p_request, '<originalTranId>');
        
        IF v_start_pos = 0 THEN
            log_message('ERROR: originalTranId tag not found in XML request');
            log_message('ABORT: Cannot process reversal without original transaction ID');
            
            -- Don't raise exception, just return without creating anything
            RETURN;
        END IF;
        
        v_start_pos := v_start_pos + LENGTH('<originalTranId>');
        v_end_pos := INSTR(p_request, '</originalTranId>', v_start_pos);
        
        IF v_end_pos = 0 THEN
            log_message('ERROR: Malformed XML - missing closing tag </originalTranId>');
            log_message('ABORT: Cannot process reversal');
            RETURN;
        END IF;
        
        v_orig_tran_str := SUBSTR(p_request, v_start_pos, v_end_pos - v_start_pos);
        v_original_tran_id := TO_NUMBER(TRIM(v_orig_tran_str));
        
        log_message('Extracted Original TranID=' || v_original_tran_id);
        
    EXCEPTION
        WHEN VALUE_ERROR THEN
            log_message('ERROR: Invalid original transaction ID format: ' || v_orig_tran_str);
            log_message('ABORT: Cannot process reversal');
            RETURN;
            
        WHEN OTHERS THEN
            v_error_msg := SQLERRM;
            log_message('ERROR: Failed to parse XML request - ' || v_error_msg);
            log_message('ABORT: Cannot process reversal');
            RETURN;
    END;
    
    /* ============ FIND & LOCK ORIGINAL TRANSACTION ============ */
    v_step := 'FIND_ORIGINAL';
    log_message('Searching for original transaction...');
    
    BEGIN
        SELECT RESULT, CUSTCARDPAN, CUSTAMT, CUSTCCY
          INTO v_original_result, v_original_card, v_original_amt, v_original_ccy
          FROM SHADOW_TRAN
         WHERE ID = v_original_tran_id
           FOR UPDATE NOWAIT;
        
        log_message('Found original transaction ID=' || v_original_tran_id);
        log_message('Original Result=' || v_original_result || ', Amount=' || v_original_amt);
        
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            log_message('ERROR: Original transaction not found (ID=' || v_original_tran_id || ')');
            log_message('ABORT: No reversal record will be created');
            RETURN;
            
        WHEN TIMEOUT_ON_RESOURCE THEN
            log_message('ERROR: Timeout locking original transaction');
            log_message('ABORT: Original transaction is locked by another process');
            RETURN;
            
        WHEN OTHERS THEN
            v_error_msg := SQLERRM;
            log_message('ERROR: Failed to lock original transaction - ' || v_error_msg);
            log_message('ABORT: Cannot process reversal');
            RETURN;
    END;
    
    /* ============ CHECK IF ALREADY REVERSED ============ */
    v_step := 'CHECK_REVERSED';
    IF v_original_result IN ('REVERSED', 'UNDONE') THEN
        log_message('WARNING: Transaction already reversed (Result=' || v_original_result || ')');
        log_message('ABORT: No new reversal record will be created');
        RETURN;
    END IF;
    
    -- Check if original was approved
    IF v_original_result NOT IN ('00001', 'APPROVED', 'COMPLETED') THEN
        log_message('ERROR: Original transaction was not approved (Result=' || v_original_result || ')');
        log_message('ABORT: Cannot reverse non-approved transaction');
        RETURN;
    END IF;
    
    /* ============ CREATE REVERSAL TRANSACTION RECORD ============ */
    v_step := 'CREATE_REVERSAL_TRAN';
    log_message('Creating reversal transaction record...');
    
    BEGIN
        INSERT INTO SHADOW_TRAN (
            ID, INSTID, REGTIME, KIND, CATEGORYCODE, CUSTCARDPAN,
            CUSTAMT, CUSTCCY, RESULT, REQUESTSTR, REQUESTLOB,
            LIFEPHASE, OPERDAY, ISREVERSAL
        ) VALUES (
            p_reversal_tran_id, NULL, SYSDATE, 'REVERSAL', 'REVERSAL',
            v_original_card, v_original_amt, v_original_ccy, 'PROCESSING', 
            SUBSTR(p_request, 1, 4000),
            CASE WHEN LENGTH(p_request) > 4000 THEN p_request END,
            'PROCESSING', TRUNC(SYSDATE), 1
        );
        
        log_message('Reversal transaction record created');
        
    EXCEPTION
        WHEN DUP_VAL_ON_INDEX THEN
            log_message('WARNING: Reversal transaction already exists');
            
            -- Check if already completed
            DECLARE
                v_existing_result VARCHAR2(250);
            BEGIN
                SELECT RESULT INTO v_existing_result
                  FROM SHADOW_TRAN
                 WHERE ID = p_reversal_tran_id;
                
                IF v_existing_result IN ('00001', 'APPROVED', 'COMPLETED') THEN
                    log_message('Reversal already completed - Result=' || v_existing_result);
                    RETURN;
                END IF;
            END;
    END;
    
    /* ============ REVERSE TRANSACTION ============ */
    v_step := 'REVERSE';
    log_message('Reversing transaction...');
    
    -- 1. Mark original as REVERSED
    UPDATE SHADOW_TRAN
       SET RESULT = 'REVERSED',
           UNDOSTATE = 'UNDONE',
           LIFEPHASE = 'REVERSED'
     WHERE ID = v_original_tran_id;
    
    log_message('Original transaction marked as REVERSED');
    
    -- 2. Rollback account balances from postings
    FOR post_rec IN (
        SELECT ACCOUNTID, SIGN, AMT
          FROM SHADOW_POSTING
         WHERE TRANID = v_original_tran_id
    ) LOOP
        UPDATE SHADOW_ACCOUNT
           SET BALANCE = NVL(BALANCE, 0) + (-post_rec.SIGN * post_rec.AMT),
               LEGERBALANCE = NVL(LEGERBALANCE, NVL(BALANCE, 0)) + (-post_rec.SIGN * post_rec.AMT),
               AVAILABLEBALANCE = NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)) + (-post_rec.SIGN * post_rec.AMT)
         WHERE ID = post_rec.ACCOUNTID;
        
        log_message('Reversed balance for Account=' || post_rec.ACCOUNTID || 
                   ', Amount=' || (-post_rec.SIGN * post_rec.AMT));
    END LOOP;
    
    -- 3. Release holds if any
    UPDATE SHADOW_HOLD
       SET STATUS = 3,
           CLOSETIME = SYSDATE,
           CLOSEDAY = TRUNC(SYSDATE)
     WHERE CREATINGTRANID = v_original_tran_id
       AND STATUS = 1;
    
    IF SQL%ROWCOUNT > 0 THEN
        log_message('Released ' || SQL%ROWCOUNT || ' holds');
        
        -- Restore available balance from holds
        FOR hold_rec IN (
            SELECT ACCOUNTID, SIGN, AMT
              FROM SHADOW_HOLD
             WHERE CREATINGTRANID = v_original_tran_id
               AND STATUS = 3
        ) LOOP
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
            
            log_message('Restored hold for Account=' || hold_rec.ACCOUNTID);
        END LOOP;
    END IF;
    
    -- 4. Update reversal transaction as successful
    UPDATE SHADOW_TRAN
       SET RESULT = '00001',
           LIFEPHASE = 'COMPLETED',
           RESULTCOMMENT = 'Reversed TranID=' || v_original_tran_id
     WHERE ID = p_reversal_tran_id;
    
    log_message('=== REVERSAL COMPLETED SUCCESSFULLY ===');
    log_message('Original TranID=' || v_original_tran_id || ' has been reversed');
    
EXCEPTION
    WHEN OTHERS THEN
        v_error_msg := SQLERRM;
        log_message('FATAL ERROR: ' || v_error_msg);
        log_message('Stack: ' || DBMS_UTILITY.FORMAT_ERROR_STACK);
        
        -- Try to delete reversal transaction if it was created
        BEGIN
            DELETE FROM SHADOW_TRAN WHERE ID = p_reversal_tran_id;
            log_message('Reversal transaction deleted due to error');
        EXCEPTION
            WHEN OTHERS THEN
                log_message('Could not delete reversal transaction');
        END;
        
        -- Don't re-raise - let it return gracefully
        log_message('ABORT: Reversal failed');
END pr_reverse_transaction;
/