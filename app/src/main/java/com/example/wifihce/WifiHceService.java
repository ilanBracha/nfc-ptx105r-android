package com.example.wifihce;

import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;
import android.util.Log;

public class WifiHceService extends HostApduService {

    private static final String TAG = "WifiHceService";

    // Standard NDEF AID
    private static final byte[] NDEF_AID = {
        (byte)0xD2, (byte)0x76, (byte)0x00, (byte)0x00,
        (byte)0x85, (byte)0x01, (byte)0x01
    };

    // SELECT AID command header
    private static final byte[] SELECT_AID_HEADER = {
        (byte)0x00, (byte)0xA4, (byte)0x04, (byte)0x00
    };

    // SELECT FILE for Capability Container (CC) = 0xE103
    private static final byte[] SELECT_CC_FILE = {
        (byte)0x00, (byte)0xA4, (byte)0x00, (byte)0x0C,
        (byte)0x02, (byte)0xE1, (byte)0x03
    };

    // SELECT FILE for NDEF file = 0xE104
    private static final byte[] SELECT_NDEF_FILE = {
        (byte)0x00, (byte)0xA4, (byte)0x00, (byte)0x0C,
        (byte)0x02, (byte)0xE1, (byte)0x04
    };

    // READ BINARY command
    private static final byte[] READ_BINARY_HEADER = {
        (byte)0x00, (byte)0xB0
    };

    // Status words
    private static final byte[] SUCCESS_SW       = { (byte)0x90, (byte)0x00 };
    private static final byte[] FAILURE_SW       = { (byte)0x6A, (byte)0x82 };
    private static final byte[] UNKNOWN_CMD_SW   = { (byte)0x6D, (byte)0x00 };

    // WiFi WSC raw payload (application/vnd.wfa.wsc, 61 bytes)
    private static final byte[] WSC_PAYLOAD = {
        (byte)0x10, (byte)0x0E, (byte)0x00, (byte)0x39,
        (byte)0x10, (byte)0x26, (byte)0x00, (byte)0x01, (byte)0x01,
        (byte)0x10, (byte)0x45, (byte)0x00, (byte)0x0C,
        (byte)0x43, (byte)0x65, (byte)0x6C, (byte)0x65, (byte)0x6E,
        (byte)0x6F, (byte)0x50, (byte)0x75, (byte)0x62, (byte)0x6C,
        (byte)0x69, (byte)0x63,
        (byte)0x10, (byte)0x03, (byte)0x00, (byte)0x02, (byte)0x00, (byte)0x20,
        (byte)0x10, (byte)0x0F, (byte)0x00, (byte)0x02, (byte)0x00, (byte)0x0C,
        (byte)0x10, (byte)0x27, (byte)0x00, (byte)0x0A,
        (byte)0x43, (byte)0x65, (byte)0x6C, (byte)0x65, (byte)0x6E,
        (byte)0x6F, (byte)0x34, (byte)0x59, (byte)0x6F, (byte)0x75,
        (byte)0x10, (byte)0x20, (byte)0x00, (byte)0x06,
        (byte)0xFF, (byte)0xFF, (byte)0xFF, (byte)0xFF, (byte)0xFF, (byte)0xFF
    };

    // NDEF record: TNF=0x02 (Media), type="application/vnd.wfa.wsc"
    // type length = 22, payload length = 61
    private static final byte[] NDEF_TYPE = "application/vnd.wfa.wsc".getBytes();

    // Full NDEF message built at init
    private byte[] mNdefMessage;
    // CC file content
    private byte[] mCCFile;

    // State machine
    private static final int STATE_NONE      = 0;
    private static final int STATE_AID_SEL   = 1;
    private static final int STATE_CC_SEL    = 2;
    private static final int STATE_NDEF_SEL  = 3;
    private int mState = STATE_NONE;

    @Override
    public void onCreate() {
        super.onCreate();
        mNdefMessage = buildNdefMessage();
        mCCFile      = buildCCFile(mNdefMessage.length);
        Log.d(TAG, "NDEF message length: " + mNdefMessage.length);
    }

    // -----------------------------------------------------------------------
    // NDEF message builder
    // -----------------------------------------------------------------------
    private byte[] buildNdefMessage() {
        // NDEF record header flags: MB=1, ME=1, SR=0 (use 4-byte length), TNF=0x02
        byte flags = (byte) 0xC2; // 1100 0010
        byte typeLength = (byte) NDEF_TYPE.length; // 22
        int payloadLen = WSC_PAYLOAD.length;        // 61

        // Record: flags(1) + typeLen(1) + payloadLen(4) + type(22) + payload(61) = 89 bytes
        int recordLen = 1 + 1 + 4 + NDEF_TYPE.length + payloadLen;

        // NDEF file: 2-byte NDEF message length prefix + record
        byte[] ndefFile = new byte[2 + recordLen];
        int i = 0;
        // NDEF message length (big-endian)
        ndefFile[i++] = (byte)((recordLen >> 8) & 0xFF);
        ndefFile[i++] = (byte)(recordLen & 0xFF);
        // Record header
        ndefFile[i++] = flags;
        ndefFile[i++] = typeLength;
        // 4-byte payload length
        ndefFile[i++] = (byte)((payloadLen >> 24) & 0xFF);
        ndefFile[i++] = (byte)((payloadLen >> 16) & 0xFF);
        ndefFile[i++] = (byte)((payloadLen >> 8)  & 0xFF);
        ndefFile[i++] = (byte)(payloadLen & 0xFF);
        // Type
        System.arraycopy(NDEF_TYPE, 0, ndefFile, i, NDEF_TYPE.length);
        i += NDEF_TYPE.length;
        // Payload
        System.arraycopy(WSC_PAYLOAD, 0, ndefFile, i, WSC_PAYLOAD.length);
        return ndefFile;
    }

    // Capability Container file (15 bytes standard)
    private byte[] buildCCFile(int ndefFileSize) {
        return new byte[]{
            (byte)0x00, (byte)0x0F,             // CC length = 15
            (byte)0x20,                          // Mapping version 2.0
            (byte)0x00, (byte)0x3B,             // Max R-APDU = 59
            (byte)0x00, (byte)0x34,             // Max C-APDU = 52
            (byte)0x04,                          // T of NDEF file control TLV
            (byte)0x06,                          // L = 6
            (byte)0xE1, (byte)0x04,             // NDEF file ID
            (byte)((ndefFileSize >> 8) & 0xFF),  // NDEF file max size (high)
            (byte)(ndefFileSize & 0xFF),          // NDEF file max size (low)
            (byte)0x00,                          // Read access: open
            (byte)0xFF                           // Write access: none
        };
    }

    // -----------------------------------------------------------------------
    // APDU processing
    // -----------------------------------------------------------------------
    @Override
    public byte[] processCommandApdu(byte[] apdu, Bundle extras) {
        if (apdu == null || apdu.length < 4) return FAILURE_SW;

        Log.d(TAG, "APDU received: " + bytesToHex(apdu));

        // SELECT AID
        if (startsWith(apdu, SELECT_AID_HEADER)) {
            int aidLen = apdu[4] & 0xFF;
            if (apdu.length >= 5 + aidLen) {
                byte[] aid = new byte[aidLen];
                System.arraycopy(apdu, 5, aid, 0, aidLen);
                if (java.util.Arrays.equals(aid, NDEF_AID)) {
                    mState = STATE_AID_SEL;
                    Log.d(TAG, "AID selected");
                    return SUCCESS_SW;
                }
            }
            return FAILURE_SW;
        }

        // SELECT FILE
        if (startsWith(apdu, new byte[]{(byte)0x00, (byte)0xA4, (byte)0x00, (byte)0x0C})) {
            if (apdu.length >= 7) {
                byte fh = apdu[5], fl = apdu[6];
                if (fh == (byte)0xE1 && fl == (byte)0x03) {
                    mState = STATE_CC_SEL;
                    Log.d(TAG, "CC file selected");
                    return SUCCESS_SW;
                } else if (fh == (byte)0xE1 && fl == (byte)0x04) {
                    mState = STATE_NDEF_SEL;
                    Log.d(TAG, "NDEF file selected");
                    return SUCCESS_SW;
                }
            }
            return FAILURE_SW;
        }

        // READ BINARY
        if (startsWith(apdu, READ_BINARY_HEADER)) {
            int offset = ((apdu[2] & 0xFF) << 8) | (apdu[3] & 0xFF);
            int le     = apdu.length > 4 ? (apdu[4] & 0xFF) : 0;
            if (le == 0) le = 256;

            byte[] file = (mState == STATE_CC_SEL) ? mCCFile : mNdefMessage;
            if (offset >= file.length) return FAILURE_SW;

            int end  = Math.min(offset + le, file.length);
            int len  = end - offset;
            byte[] resp = new byte[len + 2];
            System.arraycopy(file, offset, resp, 0, len);
            resp[len]   = (byte)0x90;
            resp[len+1] = (byte)0x00;
            Log.d(TAG, "READ BINARY offset=" + offset + " len=" + len);
            return resp;
        }

        Log.w(TAG, "Unknown APDU");
        return UNKNOWN_CMD_SW;
    }

    @Override
    public void onDeactivated(int reason) {
        mState = STATE_NONE;
        Log.d(TAG, "Deactivated, reason=" + reason);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------
    private boolean startsWith(byte[] arr, byte[] prefix) {
        if (arr.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++)
            if (arr[i] != prefix[i]) return false;
        return true;
    }

    private String bytesToHex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02X ", x));
        return sb.toString().trim();
    }
}
