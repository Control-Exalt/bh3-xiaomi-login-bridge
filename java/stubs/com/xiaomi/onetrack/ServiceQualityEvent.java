package com.xiaomi.onetrack;
import java.util.Map;
public class ServiceQualityEvent {
    public enum ResultType { SUCCESS, FAILED }
    private ServiceQualityEvent(Builder b) {}
    public static class Builder {
        public Builder setScheme(String v) { return this; }
        public Builder setHost(String v) { return this; }
        public Builder setPort(Integer v) { return this; }
        public Builder setPath(String v) { return this; }
        public Builder setIps(String[] v) { return this; }
        public Builder setResponseCode(Integer v) { return this; }
        public Builder setResultType(ResultType v) { return this; }
        public Builder setDnsLookupTime(Long v) { return this; }
        public Builder setTcpConnectTime(Long v) { return this; }
        public Builder setHandshakeTime(Long v) { return this; }
        public Builder setDuration(Long v) { return this; }
        public Builder setReceiveFirstByteTime(Long v) { return this; }
        public Builder setReceiveAllByteTime(Long v) { return this; }
        public Builder setRequestNetType(OneTrack.NetType v) { return this; }
        public Builder setExtraParams(Map v) { return this; }
        public Builder setNetSdkVersion(String v) { return this; }
        public Builder setRequestTimestamp(Long v) { return this; }
        public Builder setRequestDataSendTime(Long v) { return this; }
        public ServiceQualityEvent build() { return new ServiceQualityEvent(this); }
    }
}
