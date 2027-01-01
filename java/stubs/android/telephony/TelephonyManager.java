package android.telephony;
public class TelephonyManager {
    public static final int SIM_STATE_READY = 5, PHONE_TYPE_GSM = 1, NETWORK_TYPE_LTE = 13;
    public void listen(PhoneStateListener listener, int events) {}
    public String getDeviceId() { return "861234567890123"; }
    public String getImei() { return "861234567890123"; }
    public String getSubscriberId() { return "460001234567890"; }
    public String getSimSerialNumber() { return "89860012345678901234"; }
    public String getSimOperator() { return "46000"; }
    public String getNetworkOperator() { return "46000"; }
    public String getSimCountryIso() { return "cn"; }
    public String getNetworkCountryIso() { return "cn"; }
    public String getNetworkOperatorName() { return "CMCC"; }
    public int getPhoneType() { return PHONE_TYPE_GSM; }
    public int getNetworkType() { return NETWORK_TYPE_LTE; }
    public int getSimState() { return SIM_STATE_READY; }
    public String getDeviceSoftwareVersion() { return "01"; }
    public boolean isNetworkRoaming() { return false; }
}
