package com.yourcompany.cbs.messages.packager;


import java.io.*;
import java.nio.charset.*;
import java.util.*;

import org.jpos.iso.*;
import org.jpos.util.*;

/**
 * CustomPackager — mô phỏng phong cách của TripleBitmapPackager,
 * có hỗ trợ header A4M và xử lý subfield cho field 3.
 */
public class CustomPackager extends ISOBasePackager {

    private static final boolean pad = true;
    private static final int HEADER_LENGTH = 8;

    // ✅ Định nghĩa các field chính
    protected ISOFieldPackager[] fld = {
            /*000*/ new IFB_NUMERIC(4, "MESSAGE TYPE INDICATOR", pad),
            /*001*/ new IFB_BITMAP(16, "BIT MAP (PRIMARY + SECONDARY)"),
            /*002*/ new IFE_LLNUM( 19, "PAN - PRIMARY ACCOUNT NUMBER"),
            /*003*/ new IFB_NUMERIC (  7, "PROCESSING CODE", true),
            /*004*/ new IFB_NUMERIC ( 12, "AMOUNT, TRANSACTION", true),
            /*005*/ new IFB_NUMERIC ( 12, "AMOUNT, SETTLEMENT", true),
            /*006*/ new IFB_NUMERIC ( 12, "AMOUNT, CARDHOLDER BILLING", true),
            /*007*/ new IFB_NUMERIC ( 10, "TRANSMISSION DATE AND TIME", true),
            /*008*/ new IFB_NUMERIC (  8, "AMOUNT, CARDHOLDER BILLING FEE", true),
            /*009*/ new IFB_NUMERIC (  8, "CONVERSION RATE, SETTLEMENT", true),
            /*010*/ new IFB_NUMERIC (  8, "CONVERSION RATE, CARDHOLDER BILLING", true),
            /*011*/ new IFB_NUMERIC (  6, "SYSTEM TRACE AUDIT NUMBER", pad),
            /*012*/ new IFB_NUMERIC (  6, "TIME, LOCAL TRANSACTION", true),
            /*013*/ new IFB_NUMERIC (  4, "DATE, LOCAL TRANSACTION", true),
            /*014*/ new IFB_NUMERIC (  4, "DATE, EXPIRATION", true),
            /*015*/ new IFB_NUMERIC (  4, "DATE, SETTLEMENT", true),
            /*016*/ new IFB_NUMERIC (  4, "DATE, CONVERSION", true),
            /*017*/ new IFB_NUMERIC (  4, "DATE, CAPTURE", true),
            /*018*/ new IFB_NUMERIC (  4, "SIC/MCC", true),
            /*019*/ new IFB_NUMERIC (  3, "ACQUIRING INSTITUTION COUNTRY CODE", true),
            /*020*/ new IFB_NUMERIC (  3, "PAN EXTENDED COUNTRY CODE", true),
            /*021*/ new IFB_NUMERIC (  3, "FORWARDING INSTITUTION COUNTRY CODE", true),
            /*022*/ new IFB_NUMERIC (  3, "POINT OF SERVICE ENTRY MODE", true),
            /*023*/ new IFB_NUMERIC (  3, "MBR", true),
            /*024*/ new IFB_NUMERIC (  4, "NETWORK INTERNATIONAL IDENTIFIEER", true),
            /*025*/ new IFB_NUMERIC (  3, "POINT OF SERVICE CONDITION CODE", true),
            /*026*/ new IFB_NUMERIC (  4, "MESSAGE REASON CODE", true),
            /*027*/ new IFB_NUMERIC (  2, "AUTHORIZATION IDENTIFICATION RESP LEN",true),
            /*028*/ new IFE_CHAR  (  9, "AMOUNT, TRANSACTION FEE"),
            /*029*/ new IFE_CHAR  (  9, "AMOUNT, SETTLEMENT FEE"),
            /*030*/ new IFE_CHAR  (  9, "AMOUNT, TRANSACTION PROCESSING FEE"),
            /*031*/ new IFE_CHAR(  50, "AMOUNT, SETTLEMENT PROCESSING FEE"),
            /*032*/ new IFB_LLHNUM  ( 11, "ACQUIRING INSTITUTION IDENT CODE", pad),
            /*033*/ new IFB_LLHNUM  ( 11, "FORWARDING INSTITUTION IDENT CODE", pad),
            /*034*/ new IFB_LLLLCHAR(3074, "Acceptance Environment Data"),
            /*035*/ new IFE_LLNUM(37, "TRACK 2 DATA"),
            /*036*/ new IFB_LLHNUM  (104, "TRACK 3 DATA", pad),
            /*037*/ new IFE_CHAR    ( 12, "RETRIEVAL REFERENCE NUMBER"),
            /*038*/ new IFE_CHAR    (  6, "AUTHORIZATION IDENTIFICATION RESPONSE"),
            /*039*/ new IFB_NUMERIC    (  5, "RESPONSE CODE",true),
            /*040*/ new IFE_CHAR    (  3, "SERVICE RESTRICTION CODE"),
            /*041*/ new IFE_LLCHAR    (  16, "CARD ACCEPTOR TERMINAL IDENTIFICACION"),
            /*042*/ new IFE_CHAR    ( 15, "CARD ACCEPTOR IDENTIFICATION CODE" ),
            /*043*/ new IFE_CHAR    ( 222, "CARD ACCEPTOR NAME/LOCATION"),
            /*044*/ new IFE_CHAR( 2, "PIN/CVV VERIFICATION RESULT"),
            /*045*/ new IFB_LLHECHAR( 76, "TRACK 1 DATA"),
            /*046*/ new IFB_LLHECHAR ( 217, "Amounts, Fees"),
            /*047*/ new IFB_LLHECHAR ( 255, "ADDITIONAL DATA - NATIONAL"),
            /*048*/ new IFE_CHAR ( 31, "REFERENCE TO OTHER TRANSACTION"),
            /*049*/ new IFB_NUMERIC (  3, "CURRENCY CODE, TRANSACTION", true),
            /*050*/ new IFB_NUMERIC (  3, "CURRENCY CODE, SETTLEMENT", true),
            /*051*/ new IFB_NUMERIC (  3, "CURRENCY CODE, CARDHOLDER BILLING", true),
            /*052*/ new IFB_HEX(  16, "PIN DATA",true   ),
            /*053*/ new IFB_BINARY ( 48, "SECURITY RELATED CONTROL INFORMATION"),
            /*054*/ new IFB_NUMERIC(12, "ADJUSTMENT AMOUNTS",true),
            /*055*/ new IFB_LLHBINARY(255, "ICC SYSTEM RELATED DATA"),
            /*056*/ new IFB_LLLLCHAR ( 3074, "RESERVED ISO"),
            /*057*/ new IFB_LLHCHAR ( 99, "RESERVED NATIONAL"),
            /*058*/ new IFB_LLHCHAR ( 99, "RESERVED NATIONAL"),
            /*059*/ new IFB_LLHECHAR( 14, "NATIONAL POS GEOGRAPHIC DATA"),
            /*060*/ new IFB_LLHBINARY(  12, "RESERVED PRIVATE"),
            /*061*/ new IFE_CHAR( 14, "CARD ISSUER DATA"),
            /*062*/ new IFE_LLLCHAR( 999, "EXTERNAL TRANSACTION ATTRIBUTES"),
            /*063*/ new IFB_HEX(16, "NEW PIN", true),
            /*064*/ new IFB_HEX  (  16, "MESSAGE AUTHENTICATION CODE FIELD", pad),
            /*065*/ new IFB_BINARY  (  1, "BITMAP, EXTENDED"),
            /*066*/ new IFB_NUMERIC (  1, "SETTLEMENT CODE", true),
            /*067*/ new IFB_NUMERIC (  1, "EXTENDED PAYMENT CODE", true),
            /*068*/ new IFB_NUMERIC (  3, "RECEIVING INSTITUTION COUNTRY CODE", true),
            /*069*/ new IFB_NUMERIC (  3, "SETTLEMENT INSTITUTION COUNTRY CODE", true),
            /*070*/ new IFB_NUMERIC(3, "Network Management Information Code",true),
            /*071*/ new IFB_NUMERIC (  4, "MESSAGE NUMBER", true),
            /*072*/ new IFB_NUMERIC (  4, "MESSAGE NUMBER LAST", true),
            /*073*/ new IFB_NUMERIC (  6, "DATE ACTION", true),
            /*074*/ new IFB_NUMERIC ( 10, "CREDITS NUMBER", true),
            /*075*/ new IFB_NUMERIC ( 10, "CREDITS REVERSAL NUMBER", true),
            /*076*/ new IFB_NUMERIC ( 10, "DEBITS NUMBER", true),
            /*077*/ new IFB_NUMERIC ( 10, "DEBITS REVERSAL NUMBER", true),
            /*078*/ new IFB_NUMERIC ( 10, "TRANSFER NUMBER", true),
            /*079*/ new IFB_NUMERIC ( 10, "TRANSFER REVERSAL NUMBER", true),
            /*080*/ new IFB_NUMERIC ( 10, "INQUIRIES NUMBER", true),
            /*081*/ new IFB_NUMERIC ( 10, "AUTHORIZATION NUMBER", true),
            /*082*/ new IFB_NUMERIC ( 12, "CREDITS, PROCESSING FEE AMOUNT", true),
            /*083*/ new IFB_NUMERIC ( 12, "CREDITS, TRANSACTION FEE AMOUNT", true),
            /*084*/ new IFB_NUMERIC ( 12, "DEBITS, PROCESSING FEE AMOUNT", true),
            /*085*/ new IFB_NUMERIC ( 12, "DEBITS, TRANSACTION FEE AMOUNT", true),
            /*086*/ new IFB_NUMERIC ( 16, "CREDITS, AMOUNT", true),
            /*087*/ new IFB_NUMERIC ( 16, "CREDITS, REVERSAL AMOUNT", true),
            /*088*/ new IFB_NUMERIC ( 16, "DEBITS, AMOUNT", true),
            /*089*/ new IFB_NUMERIC ( 16, "DEBITS, REVERSAL AMOUNT", true),
            /*090*/ new IFB_NUMERIC ( 42, "ORIGINAL DATA ELEMENTS", true),
            /*091*/ new IFE_CHAR    (  1, "FILE UPDATE CODE"),
            /*092*/ new IFE_CHAR    (  2, "FILE SECURITY CODE"),
            /*093*/ new IFE_CHAR    (  5, "RESPONSE INDICATOR"),
            /*094*/ new IFE_CHAR    (  7, "SERVICE INDICATOR"),
            /*095*/ new IFB_NUMERIC    ( 24, "REPLACEMENT AMOUNTS", true),
            /*096*/ new IFB_HEX(  16, "MESSAGE SECURITY CODE", pad),
            /*097*/ new IFE_CHAR  ( 17, "AMOUNT, NET SETTLEMENT"),
            /*098*/ new IFE_CHAR    ( 25, "PAYEE"),
            /*099*/ new IFB_LLHNUM  ( 11, "SETTLEMENT INSTITUTION IDENT CODE", pad),
            /*100*/ new IFB_LLHNUM  ( 11, "RECEIVING INSTITUTION IDENT CODE", pad),
            /*101*/ new IFB_LLHECHAR( 17, "FILE NAME"),
            /*102*/ new IFE_LLCHAR ( 30, "ACCOUNT IDENTIFICATION 1"),
            /*103*/ new IFE_LLCHAR ( 30, "ACCOUNT IDENTIFICATION 2"),

            /*104*/ new IF_CHAR(4, "HOST NET IDENTIFICATION"),
            /*105*/ new IFB_NUMERIC ( 25, "ACCOUNT BALANCE DATA", pad),
            /*106*/ new IFB_NUMERIC(46, "MULTI CURRENCY DATA", true),
            /*107*/ new IFB_LLCHAR ( 12, "FINAL RRN"),
            /*108*/ new IFB_LLLCHAR ( 999, "REGIONAL LISTING DATA/STRING MESSAGE"),
            /*109*/ new IFB_LLLCHAR ( 999, "MULTI ACCOUNT DATA"),
            /*110*/ new IFB_LLCHAR ( 9, "NUMERIC MESSAGE"),
            /*111*/ new IFB_LLCHAR ( 99, "ACCOUNT IDENTIFICATION 2"),
            /*112*/ new IFB_LLHECHAR ( 255, "RESERVED NATIONAL USE"),
            /*113*/ new IFB_LLHECHAR ( 255, "RESERVED NATIONAL USE"),
            /*114*/ new IFB_LLLCHAR ( 250, "MINI_STATEMENT DATA"),
            /*115*/ new IFB_LLLLCHAR ( 9999, "STATEMENT DATA"),
            /*116*/ new IFB_LLLLCHAR ( 9999, "BILLING DATA"),
            /*117*/ new IFB_LLHECHAR ( 255, "RESERVED NATIONAL USE"),
            /*118*/ new IFB_LLHBINARY( 255, "INTRA-COUNTRY DATA"),
            /*119*/ new IFB_LLHECHAR ( 255, "RESERVED NATIONAL USE"),
            /*120*/ new IFB_LLLLCHAR  (  3074, "Auxiliary Transaction Data/Original Msg Type ID"),
            /*121*/ new IFB_LLCHAR ( 47, "ADDITIONAL POS DATA"),
            /*122*/ new IFB_LLCHAR ( 48, "3D-SECURE DATA"),
            /*123*/ new IFE_LLLCHAR( 999, "MISCELLANEOUS TRANSACTION ATTRIBUTES"),
            /*124*/ new IFA_LLLLLCHAR( 9999, "MISCELLANEOUS TRANSACTION ATTRIBUTES 2"),
            /*125*/ new IFB_LLLLCHAR( 9999, "ADMINISTRATIVE TRANSACTION DATA"),
            /*126*/ new IFB_LLCHAR ( 34, "PRE_AUTHORIZATION PARAMETERS"), //ISOMsgFieldPackager(
            //                    new IFB_LLHBINARY (255, "Field 126"),
            //                    new F126Packager()),
            /*127*/ new IFB_LLLLCHAR( 9999, "ADDITIONAL INFOMATION"), //new ISOMsgFieldPackager(
            //                    new IFB_LLHBINARY (255, "FILE RECORD(S) ACTION/DATA"),
            //                    new F127Packager()),
            /*128*/ new IFB_HEX(16, "Message Authentication Code", pad),
    };

    public CustomPackager() {
        super();
        setFieldPackager(fld);
    }

    /**
     * ✅ PACK: Gắn header + pack body ISO8583
     */
    @Override
    public byte[] pack(ISOComponent m) throws ISOException {
        LogEvent evt = new LogEvent(this, "pack");
        try {
            ISOMsg msg = (ISOMsg) m;
            ByteArrayOutputStream result = new ByteArrayOutputStream();

            evt.addMessage("===== 🧩 PACK START =====");
            evt.addMessage("Message type: " + msg.getClass().getSimpleName());
            evt.addMessage("Fields present: " + msg.getChildren().keySet());
            evt.addMessage("-------------------------------------------");

            // === 1️⃣ HEADER ===
            byte[] header;
            if (msg.getHeader() != null) {
                header = msg.getHeader();
                evt.addMessage("Header found → HEX=" + ISOUtil.hexString(header));
            } else {
                header = "A4M09000".getBytes(StandardCharsets.US_ASCII);
                evt.addMessage("Header not found → using default 'A4M09000'");
            }
            result.write(header);
            evt.addMessage(String.format(
                    "[LEN] Header = %d bytes | ASCII='%s' | HEX=%s",
                    header.length, new String(header), ISOUtil.hexString(header)
            ));

            // === 2️⃣ MTI ===
            String mti = msg.getMTI();
            byte[] mtiBytes = mti.getBytes(StandardCharsets.US_ASCII);
            result.write(mtiBytes);
            evt.addMessage(String.format(
                    "[LEN] MTI = %d bytes | ASCII='%s' | HEX=%s",
                    mtiBytes.length, mti, ISOUtil.hexString(mtiBytes)
            ));

            // === 3️⃣ PACK BODY (bitmap + data) ===
            byte[] body = super.pack(m);
            evt.addMessage("[DEBUG] Body length after super.pack = " + body.length);

            // Lấy bitmap từ body
            int bitmapLen = 16; // mặc định primary bitmap = 16 bytes (128 bit)

// Kiểm xem có secondary bitmap không
            if ((body[0] & 0x80) != 0) { // bit đầu tiên = 1 → có secondary bitmap
                bitmapLen = 32;
            }

            byte[] bitmap = Arrays.copyOfRange(body, 2, bitmapLen + 2);
            String bitmaStr = Util.byteArr2String(bitmap);
            evt.addMessage(String.format(
                    "[DEBUG] Bitmap length=%d | HEX=%s",
                    bitmap.length, Util.asciiToHex(bitmaStr)
            ));
            result.write(ISOUtil.hex2byte(Util.asciiToHex(bitmaStr)));

            // === 4️⃣ PACK FIELDS ===
            ByteArrayOutputStream fieldStream = new ByteArrayOutputStream();

            for (int i = 2; i <= msg.getMaxField(); i++) {
                if (!msg.hasField(i)) continue;

                ISOComponent c = msg.getComponent(i);
                ISOFieldPackager fp = getFieldPackager(i);
                if (fp == null) {
                    evt.addMessage(String.format("⚠️ F%-3d : packager is null → skip", i));
                    continue;
                }

                Object value = c.getValue();
                if (value == null) continue;

                String asciiValue = value.toString().trim();
                String hexValue = Util.asciiToHex(asciiValue);

                byte[] packed = Util.string2ByteArr(hexValue);
                fieldStream.write(packed);

                evt.addMessage(String.format(
                        "[LEN] F%-3d = %d bytes | ASCII='%s' | HEX=%s",
                        i, packed.length, asciiValue, ISOUtil.hexString(packed)
                ));
            }

            byte[] fieldBytes = fieldStream.toByteArray();
            result.write(fieldBytes);
            evt.addMessage("-------------------------------------------");
            evt.addMessage(String.format("[LEN] Total fields data = %d bytes", fieldBytes.length));

            // === 5️⃣ TỔNG HỢP ===
            byte[] finalMsg = result.toByteArray();
            evt.addMessage("-------------------------------------------");
            evt.addMessage(String.format("[LEN] Final message total = %d bytes", finalMsg.length));
            evt.addMessage("Final HEX: " + ISOUtil.hexString(finalMsg));
            evt.addMessage("Final ASCII: " + new String(finalMsg, StandardCharsets.US_ASCII));
            evt.addMessage("===== ✅ PACK COMPLETE =====");

            return finalMsg;

        } catch (Exception e) {
            evt.addMessage("[ERROR] " + e.getMessage());
            throw new ISOException("Pack failed: " + e.getMessage(), e);
        } finally {
            Logger.log(evt);
        }
    }




    @Override
    public int unpack(ISOComponent m, byte[] b) throws ISOException {
        LogEvent evt = new LogEvent(this, "unpack");
        int consumed = 0;

        try {
            ISOMsg msg = (ISOMsg) m;

            // ✳ Hiển thị message ban đầu
            String rawStr = new String(b);
            evt.addMessage("[RAW] Input length=" + b.length);
            evt.addMessage("[RAW] HEX   : " + ISOUtil.hexString(b));
            evt.addMessage("[RAW] ASCII : " + rawStr);

            // ✳ Nếu là HEX string → convert sang byte thực
            byte[] msgBytes = b;

            // ✳ Header
            if (HEADER_LENGTH > 0) {
                evt.addMessage(String.format(
                        ">>> Parsing Header: start=%d, HEADER_LENGTH=%d, remaining=%d",
                        consumed, HEADER_LENGTH, msgBytes.length - consumed
                ));

                byte[] h = Arrays.copyOfRange(msgBytes, 0, HEADER_LENGTH);
                msg.setHeader(h);
                consumed += HEADER_LENGTH;
                try {
                    HeaderParser.Header header = HeaderParser.parse(h);
                    evt.addMessage(String.format(
                            "Header parsed → HEX=%s, ASCII=%s, Object=%s",
                            ISOUtil.hexString(h), new String(h), header
                    ));
                } catch (Exception ex) {
                    evt.addMessage("Header parse failed: " + ex.getMessage());
                }
                evt.addMessage(String.format("<<< Done Header: consumed=%d, remaining=%d",
                        consumed, msgBytes.length - consumed));
            }

            // ✳ MTI — Đọc gấp đôi length HEX rồi convert sang ASCII
            evt.addMessage(String.format(">>> Parsing MTI: start=%d, remaining=%d",
                    consumed, msgBytes.length - consumed));

            ISOComponent mti = fld[0].createComponent(0);
            int usedMti = fld[0].unpack(mti, msgBytes, consumed);

            int mtiHexLen = usedMti * 2;
            byte[] mtiHexBytes = Arrays.copyOfRange(msgBytes, consumed, consumed + mtiHexLen);
            String mtiHexStr = ISOUtil.hexString(mtiHexBytes);
            String mtiAscii = new String(ISOUtil.hex2byte(mtiHexStr));

            mti.setValue(mtiAscii);
            consumed += mtiHexLen;
            msg.set(mti);
            evt.addMessage(String.format("MTI parsed → HEX=%s → ASCII=%s", mtiHexStr, mtiAscii));
            evt.addMessage(String.format("<<< Done MTI: consumed=%d, remaining=%d",
                    consumed, msgBytes.length - consumed));

            // ✳ Bitmap
            evt.addMessage(String.format(">>> Parsing Bitmap: start=%d, remaining=%d",
                    consumed, msgBytes.length - consumed));

            BitmapParser.BitmapResult bmResult = BitmapParser.parseBitmaps(msgBytes, consumed);
            consumed += bmResult.totalLength;
            ISOBitMap bitmap = new ISOBitMap(-1);
            bitmap.setValue(bmResult.combinedBits);
            msg.set(bitmap);

            evt.addMessage("Bitmap HEX list: " + bmResult.bitmapsHex);
            List<Integer> active = new ArrayList<>();
            for (int i = 0; i < bmResult.combinedBits.length(); i++) {
                if (bmResult.combinedBits.get(i)) active.add(i + 1);
            }
            evt.addMessage("Active fields → " + active);
            evt.addMessage(String.format("<<< Done Bitmap: consumed=%d, remaining=%d",
                    consumed, msgBytes.length - consumed));

            // ✳ Fields
            evt.addMessage("--- Parsing Fields ---");
            for (int field = getFirstField(); field < fld.length; field++) {
                int bitIndex = field - 1;
                if (bitIndex < 0) continue;
                if (bmResult.combinedBits.get(bitIndex)) {
                    if (fld[field] == null) continue;

                    ISOComponent c = fld[field].createComponent(field);
                    evt.addMessage(String.format(
                            ">>> Pre-Unpack F%-3d: consumed=%d, remaining=%d, msgLen=%d",
                            field, consumed, (msgBytes.length - consumed), msgBytes.length
                    ));
                    int used = -1;
                    if(fld[field].getClass().getSimpleName().contains("IFE") || fld[field].getClass().getSimpleName().contains("IFA") ) {
                        used = fld[field].unpack(c, msgBytes, consumed);
                    }else {
                        used = fld[field].unpack(c, msgBytes, consumed) * 2;
                    }

                    //System.out.println("================= " + fld[field].getClass().getSimpleName());
                    int fieldLen = fld[field].getLength();  // số byte thực field này
                    if (fieldLen <= 0) {
                        evt.addMessage(String.format("F%-3d has dynamic length, rely on packager unpack()", field));
                        fieldLen = msgBytes.length - consumed; // fallback
                    }
                    used = Math.min(used, fieldLen);
                    evt.addMessage(String.format(
                            "F%-3d: unpack() returned=%d, fieldLen=%d, used(after min)=%d",
                            field, fld[field].unpack(c, msgBytes, consumed), fld[field].getLength(), used
                    ));


                    if (used <= 0) {
                        evt.addMessage(String.format("F%-3d : unpack returned %d bytes, skipping", field, used));
                        continue;
                    }




                    byte[] fieldRaw = Arrays.copyOfRange(msgBytes, consumed, consumed + used );

                    String hexStr = ISOUtil.hexString(fieldRaw);
                    String valueStr = new String(ISOUtil.hex2byte(hexStr));
                    c.setValue(valueStr);

                    evt.addMessage(String.format(
                            "<<< Post-Unpack F%-3d: used=%d, nextOffset=%d",
                            field, used , consumed + used
                    ));

                    consumed += used ;
                    msg.set(c);

                    evt.addMessage(String.format("F%-3d parsed → RAW-HEX=%s, VALUE=%s",

                            field, ISOUtil.hexString(fieldRaw), valueStr));
                }
            }

            evt.addMessage("--- Unpack Summary ---");
            evt.addMessage("Total bytes consumed: " + consumed);
            if (msgBytes.length != consumed)
                evt.addMessage("⚠ Remaining bytes: " + (msgBytes.length - consumed));

            return consumed;

        } catch (Exception e) {
            evt.addMessage(e);
            throw new ISOException("Unpack failed: " + e.getMessage());
        } finally {
            Logger.log(evt);
        }
    }



}
