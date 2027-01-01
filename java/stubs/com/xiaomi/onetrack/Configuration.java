package com.xiaomi.onetrack;
public class Configuration {
    private Configuration(Builder b) {}
    public static class Builder {
        public Builder setAppId(String v) { return this; }
        public Builder setChannel(String v) { return this; }
        public Builder setMode(OneTrack.Mode m) { return this; }
        public Builder setExceptionCatcherEnable(boolean v) { return this; }
        public Configuration build() { return new Configuration(this); }
    }
}
