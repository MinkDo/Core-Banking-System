-- =====================================================
-- UTILITY AND QUERY PROCEDURES
-- =====================================================

/* =====================================================
   PROCEDURE: pr_get_account_balance
   PURPOSE: Get current account balances with locks
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_get_account_balance(
    p_account_number IN VARCHAR2,
    p_lock_account   IN BOOLEAN DEFAULT FALSE,
    p_balance        OUT NUMBER,
    p_available      OUT NUMBER,
    p_leger          OUT NUMBER,
    p_debit_hold     OUT NUMBER,
    p_credit_hold    OUT NUMBER,
    p_result         OUT VARCHAR2
) AS
    v_account_id NUMBER;
BEGIN
    IF p_lock_account THEN
        SELECT ID, NVL(BALANCE, 0), NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)),
               NVL(LEGERBALANCE, NVL(BALANCE, 0)),
               NVL(DEBITHOLD, 0), NVL(CREDITHOLD, 0)
          INTO v_account_id, p_balance, p_available, p_leger,
               p_debit_hold, p_credit_hold
          FROM SHADOW_ACCOUNT
         WHERE NUMBER_ = p_account_number
           FOR UPDATE NOWAIT;
    ELSE
        SELECT ID, NVL(BALANCE, 0), NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)),
               NVL(LEGERBALANCE, NVL(BALANCE, 0)),
               NVL(DEBITHOLD, 0), NVL(CREDITHOLD, 0)
          INTO v_account_id, p_balance, p_available, p_leger,
               p_debit_hold, p_credit_hold
          FROM SHADOW_ACCOUNT
         WHERE NUMBER_ = p_account_number;
    END IF;
    
    p_result := '00001';
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_result := '00056';  -- Account not found
        p_balance := 0;
        p_available := 0;
        p_leger := 0;
        p_debit_hold := 0;
        p_credit_hold := 0;
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_get_account_balance;
/

/* =====================================================
   PROCEDURE: pr_reconcile_account_balance
   PURPOSE: Reconcile account balance with postings
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_reconcile_account_balance(
    p_account_id    IN NUMBER,
    p_result        OUT VARCHAR2,
    p_log           OUT CLOB
) AS
    v_current_balance   NUMBER;
    v_calculated_balance NUMBER;
    v_posting_sum       NUMBER;
    v_initial_balance   NUMBER;
    v_difference        NUMBER;
    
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
    
    v_step := 'INIT';
    log_message('=== BALANCE RECONCILIATION ===');
    log_message('Account ID=' || p_account_id);
    
    /* ============ GET CURRENT BALANCE ============ */
    v_step := 'GET_BALANCE';
    SELECT NVL(BALANCE, 0) INTO v_current_balance
      FROM SHADOW_ACCOUNT
     WHERE ID = p_account_id
       FOR UPDATE;
    
    log_message('Current balance: ' || v_current_balance);
    
    /* ============ CALCULATE FROM POSTINGS ============ */
    v_step := 'CALCULATE';
    
    -- Get initial balance (opening balance)
    BEGIN
        SELECT NVL(BALANCE, 0) INTO v_initial_balance
          FROM SHADOW_ACCOUNT
         WHERE ID = p_account_id
           AND OPENDAY = (SELECT MIN(OPENDAY) FROM SHADOW_ACCOUNT WHERE ID = p_account_id);
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            v_initial_balance := 0;
    END;
    
    -- Sum all postings
    SELECT NVL(SUM(SIGN * AMT), 0) INTO v_posting_sum
      FROM SHADOW_POSTING
     WHERE ACCOUNTID = p_account_id;
    
    v_calculated_balance := v_initial_balance + v_posting_sum;
    
    log_message('Initial balance: ' || v_initial_balance);
    log_message('Posting sum: ' || v_posting_sum);
    log_message('Calculated balance: ' || v_calculated_balance);
    
    /* ============ CHECK DIFFERENCE ============ */
    v_step := 'CHECK';
    v_difference := v_current_balance - v_calculated_balance;
    
    IF v_difference != 0 THEN
        log_message('WARNING: Balance mismatch!');
        log_message('Difference: ' || v_difference);
        p_result := '00096';
    ELSE
        log_message('Balance reconciled successfully');
        p_result := '00001';
    END IF;
    
    log_message('=== RECONCILIATION COMPLETED ===');
    
EXCEPTION
    WHEN OTHERS THEN
        log_message('ERROR: ' || SQLERRM);
        p_result := '00096';
        RAISE;
END pr_reconcile_account_balance;
/

/* =====================================================
   PROCEDURE: pr_query_transaction
   PURPOSE: Query transaction details with full history
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_query_transaction(
    p_tran_id       IN NUMBER,
    p_result        OUT VARCHAR2,
    p_tran_info     OUT SYS_REFCURSOR,
    p_holds         OUT SYS_REFCURSOR,
    p_postings      OUT SYS_REFCURSOR
) AS
BEGIN
    -- Get transaction basic info
    OPEN p_tran_info FOR
        SELECT ID, REGTIME, KIND, CATEGORYCODE, CUSTCARDPAN,
               CUSTAMT, CUSTCCY, RESULT, LIFEPHASE, UNDOSTATE,
               ISREVERSAL, APPROVALCODE, DURATION,
               DECLINEPHASE, RESULTCOMMENT
          FROM SHADOW_TRAN
         WHERE ID = p_tran_id;
    
    -- Get related holds
    OPEN p_holds FOR
        SELECT H.ID, H.ACCOUNTID, A.NUMBER_, H.KIND, H.SIGN, H.AMT,
               H.STATUS, H.CREATETIME, H.CLOSETIME, H.DESCRIPTION
          FROM SHADOW_HOLD H
          LEFT JOIN SHADOW_ACCOUNT A ON H.ACCOUNTID = A.ID
         WHERE H.CREATINGTRANID = p_tran_id
         ORDER BY H.ID;
    
    -- Get related postings
    OPEN p_postings FOR
        SELECT P.ID, P.ACCOUNTID, A.NUMBER_, P.SIGN, P.AMT,
               P.OPERDAY, P.ENTRYKIND, E.CATEGORYCODE
          FROM SHADOW_POSTING P
          LEFT JOIN SHADOW_ACCOUNT A ON P.ACCOUNTID = A.ID
          LEFT JOIN SHADOW_ENTRY E ON P.TRANID = E.TRANID AND P.ENTRYSEQ = E.SEQ
         WHERE P.TRANID = p_tran_id
         ORDER BY P.ID;
    
    p_result := '00001';
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_result := '00012';  -- Transaction not found
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_query_transaction;
/

/* =====================================================
   PROCEDURE: pr_get_account_statement
   PURPOSE: Get account statement for a period
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_get_account_statement(
    p_account_number IN VARCHAR2,
    p_from_date      IN DATE,
    p_to_date        IN DATE,
    p_result         OUT VARCHAR2,
    p_statement      OUT SYS_REFCURSOR
) AS
    v_account_id NUMBER;
BEGIN
    -- Get account ID
    SELECT ID INTO v_account_id
      FROM SHADOW_ACCOUNT
     WHERE NUMBER_ = p_account_number;
    
    -- Get statement
    OPEN p_statement FOR
        SELECT P.OPERDAY,
               P.TRANID,
               T.KIND,
               T.CATEGORYCODE,
               CASE WHEN P.SIGN = 1 THEN P.AMT ELSE 0 END AS CREDIT,
               CASE WHEN P.SIGN = -1 THEN P.AMT ELSE 0 END AS DEBIT,
               T.RESULT,
               T.APPROVALCODE,
               E.INFO AS DESCRIPTION
          FROM SHADOW_POSTING P
          JOIN SHADOW_TRAN T ON P.TRANID = T.ID
          LEFT JOIN SHADOW_ENTRY E ON P.TRANID = E.TRANID AND P.ENTRYSEQ = E.SEQ
         WHERE P.ACCOUNTID = v_account_id
           AND P.OPERDAY BETWEEN p_from_date AND p_to_date
         ORDER BY P.OPERDAY DESC, P.ID DESC;
    
    p_result := '00001';
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_result := '00056';  -- Account not found
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_get_account_statement;
/

/* =====================================================
   PROCEDURE: pr_get_pending_holds
   PURPOSE: Get all pending holds for an account
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_get_pending_holds(
    p_account_number IN VARCHAR2,
    p_result         OUT VARCHAR2,
    p_holds          OUT SYS_REFCURSOR
) AS
    v_account_id NUMBER;
BEGIN
    -- Get account ID
    SELECT ID INTO v_account_id
      FROM SHADOW_ACCOUNT
     WHERE NUMBER_ = p_account_number;
    
    -- Get pending holds
    OPEN p_holds FOR
        SELECT H.ID, H.KIND, H.SIGN, H.AMT, H.STATUS,
               H.CREATETIME, H.DESCRIPTION,
               T.KIND AS TRAN_KIND,
               T.CATEGORYCODE,
               T.CUSTCARDPAN
          FROM SHADOW_HOLD H
          LEFT JOIN SHADOW_TRAN T ON H.CREATINGTRANID = T.ID
         WHERE H.ACCOUNTID = v_account_id
           AND H.STATUS = 1  -- Active holds
         ORDER BY H.CREATETIME DESC;
    
    p_result := '00001';
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_result := '00056';
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_get_pending_holds;
/

/* =====================================================
   PROCEDURE: pr_check_duplicate_transaction
   PURPOSE: Check if transaction already exists
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_check_duplicate_transaction(
    p_card_pan      IN VARCHAR2,
    p_amount        IN NUMBER,
    p_terminal      IN VARCHAR2,
    p_time_window   IN NUMBER DEFAULT 60,  -- seconds
    p_is_duplicate  OUT BOOLEAN,
    p_original_id   OUT NUMBER,
    p_result        OUT VARCHAR2
) AS
    v_count NUMBER;
    v_cutoff_time DATE;
BEGIN
    v_cutoff_time := SYSDATE - (p_time_window / 86400);
    
    BEGIN
        SELECT ID INTO p_original_id
          FROM SHADOW_TRAN
         WHERE CUSTCARDPAN = p_card_pan
           AND CUSTAMT = p_amount
           AND TERMNAME = p_terminal
           AND REGTIME >= v_cutoff_time
           AND RESULT IN ('00001', 'APPROVED', 'COMPLETED')
           AND ROWNUM = 1
         ORDER BY REGTIME DESC;
        
        p_is_duplicate := TRUE;
        p_result := '00001';
        
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            p_is_duplicate := FALSE;
            p_original_id := NULL;
            p_result := '00001';
    END;
    
EXCEPTION
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_check_duplicate_transaction;
/

/* =====================================================
   PROCEDURE: pr_get_transaction_log
   PURPOSE: Retrieve detailed log from CLOB storage
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_get_transaction_log(
    p_tran_id       IN NUMBER,
    p_log_text      OUT CLOB,
    p_result        OUT VARCHAR2
) AS
    v_request_lob   CLOB;
    v_response_lob  CLOB;
    v_temp          VARCHAR2(32000);
BEGIN
    DBMS_LOB.CREATETEMPORARY(p_log_text, TRUE);
    
    -- Get transaction info
    SELECT REQUESTLOB, RESPONSELOB
      INTO v_request_lob, v_response_lob
      FROM SHADOW_TRAN
     WHERE ID = p_tran_id;
    
    -- Build log
    v_temp := '=== TRANSACTION LOG ===' || CHR(10);
    v_temp := v_temp || 'Transaction ID: ' || p_tran_id || CHR(10);
    v_temp := v_temp || CHR(10) || '--- REQUEST ---' || CHR(10);
    DBMS_LOB.WRITEAPPEND(p_log_text, LENGTH(v_temp), v_temp);
    
    IF v_request_lob IS NOT NULL THEN
        DBMS_LOB.APPEND(p_log_text, v_request_lob);
    END IF;
    
    v_temp := CHR(10) || CHR(10) || '--- RESPONSE ---' || CHR(10);
    DBMS_LOB.WRITEAPPEND(p_log_text, LENGTH(v_temp), v_temp);
    
    IF v_response_lob IS NOT NULL THEN
        DBMS_LOB.APPEND(p_log_text, v_response_lob);
    END IF;
    
    p_result := '00001';
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_result := '00012';
    WHEN OTHERS THEN
        p_result := '00096';
        RAISE;
END pr_get_transaction_log;
/

/* =====================================================
   FUNCTION: fn_calculate_available_balance
   PURPOSE: Calculate available balance considering holds
   ===================================================== */
CREATE OR REPLACE FUNCTION fn_calculate_available_balance(
    p_account_id IN NUMBER
) RETURN NUMBER
AS
    v_balance       NUMBER;
    v_debit_holds   NUMBER;
    v_credit_holds  NUMBER;
    v_available     NUMBER;
BEGIN
    SELECT NVL(BALANCE, 0),
           NVL(DEBITHOLD, 0),
           NVL(CREDITHOLD, 0)
      INTO v_balance, v_debit_holds, v_credit_holds
      FROM SHADOW_ACCOUNT
     WHERE ID = p_account_id;
    
    -- Available = Balance - Debit Holds
    v_available := v_balance - v_debit_holds;
    
    RETURN v_available;
    
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        RETURN 0;
    WHEN OTHERS THEN
        RETURN 0;
END fn_calculate_available_balance;
/

/* =====================================================
   FUNCTION: fn_get_hold_total
   PURPOSE: Get total active holds for an account
   ===================================================== */
CREATE OR REPLACE FUNCTION fn_get_hold_total(
    p_account_id IN NUMBER,
    p_hold_type  IN VARCHAR2 DEFAULT 'ALL'  -- 'DEBIT', 'CREDIT', 'ALL'
) RETURN NUMBER
AS
    v_total NUMBER := 0;
BEGIN
    IF p_hold_type = 'DEBIT' THEN
        SELECT NVL(SUM(AMT), 0) INTO v_total
          FROM SHADOW_HOLD
         WHERE ACCOUNTID = p_account_id
           AND STATUS = 1
           AND SIGN = -1;
    ELSIF p_hold_type = 'CREDIT' THEN
        SELECT NVL(SUM(AMT), 0) INTO v_total
          FROM SHADOW_HOLD
         WHERE ACCOUNTID = p_account_id
           AND STATUS = 1
           AND SIGN = 1;
    ELSE
        SELECT NVL(SUM(AMT), 0) INTO v_total
          FROM SHADOW_HOLD
         WHERE ACCOUNTID = p_account_id
           AND STATUS = 1;
    END IF;
    
    RETURN v_total;
    
EXCEPTION
    WHEN OTHERS THEN
        RETURN 0;
END fn_get_hold_total;
/

/* =====================================================
   PROCEDURE: pr_validate_account_transaction
   PURPOSE: Pre-validate if transaction can be processed
   ===================================================== */
CREATE OR REPLACE PROCEDURE pr_validate_account_transaction(
    p_account_number IN VARCHAR2,
    p_amount         IN NUMBER,
    p_transaction_type IN VARCHAR2,  -- 'DEBIT' or 'CREDIT'
    p_can_process    OUT BOOLEAN,
    p_result_code    OUT VARCHAR2,
    p_message        OUT VARCHAR2
) AS
    v_account_id    NUMBER;
    v_balance       NUMBER;
    v_available     NUMBER;
    v_status        CHAR(1);
    v_debit_holds   NUMBER;
BEGIN
    -- Initialize
    p_can_process := FALSE;
    p_result_code := '00096';
    p_message := 'Unknown error';
    
    -- Get account details
    BEGIN
        SELECT ID, NVL(BALANCE, 0), NVL(AVAILABLEBALANCE, NVL(BALANCE, 0)),
               STATUS, NVL(DEBITHOLD, 0)
          INTO v_account_id, v_balance, v_available, v_status, v_debit_holds
          FROM SHADOW_ACCOUNT
         WHERE NUMBER_ = p_account_number;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            p_result_code := '00056';
            p_message := 'Account not found';
            RETURN;
    END;
    
    -- Check account status
    IF v_status NOT IN ('O', 'A') THEN
        p_result_code := '00057';
        p_message := 'Account is closed or inactive';
        RETURN;
    END IF;
    
    -- Validate based on transaction type
    IF p_transaction_type = 'DEBIT' THEN
        IF v_available < p_amount THEN
            p_result_code := '00059';
            p_message := 'Insufficient available balance';
            RETURN;
        END IF;
    END IF;
    
    -- All checks passed
    p_can_process := TRUE;
    p_result_code := '00001';
    p_message := 'Transaction can be processed';
    
EXCEPTION
    WHEN OTHERS THEN
        p_can_process := FALSE;
        p_result_code := '00096';
        p_message := 'Validation error: ' || SQLERRM;
END pr_validate_account_transaction;
/