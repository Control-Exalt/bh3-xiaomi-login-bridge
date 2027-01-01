import android.content.Context;
import com.mi.milink.sdk.base.Global;
import com.mi.milink.sdk.data.ClientAppInfo;
import com.xiaomi.gamecenter.sdk.entry.MiAppEntry;
import com.xiaomi.gamecenter.sdk.entry.MiAppInfo;
import com.xiaomi.gamecenter.sdk.milink.MiLinkManager;
import com.xiaomi.gamecenter.sdk.milink.MilinkGetLoginAppAccount;
import com.xiaomi.gamecenter.sdk.milink.MilinkLoginForThirdAccount;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class MioBridge {
    static final long CHANNEL_TIMEOUT_MS = 25000L;

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }

    static Object callNoArg(Object target, String methodName) {
        if (target == null) return null;
        try {
            Method m = target.getClass().getMethod(methodName);
            return m.invoke(target);
        } catch (Throwable t) {
            try {
                for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                    try {
                        Method m = c.getDeclaredMethod(methodName);
                        m.setAccessible(true);
                        return m.invoke(target);
                    } catch (NoSuchMethodException ignored) {}
                }
            } catch (Throwable ignored2) {}
            return null;
        }
    }

    static Field findField(Class<?> cls, String name) throws NoSuchFieldException {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
    }

    static Context initEnv() throws Exception {
        Context ctx = new Context();
        ClientAppInfo.Builder b = new ClientAppInfo.Builder(20002);
        b.setAppName("misdk");
        b.setPackageName("com.xiaomi.gamecenter.sdk.service");
        b.setReleaseChannel("RELEASE");
        b.setVersionName("3.2.8.2");
        b.setVersionCode(32802);
        b.setLinkMode(1);
        ClientAppInfo info = b.build();
        Global.init(ctx, info);

        MiAppInfo miAppInfo = new MiAppInfo();
        miAppInfo.setAppId("2882303761517502034");
        miAppInfo.setAppKey("5841750261034");
        miAppInfo.setCtx(ctx);
        return ctx;
    }

    static MiAppEntry appEntry(Context ctx) {
        MiAppInfo miAppInfo = new MiAppInfo();
        miAppInfo.setAppId("2882303761517502034");
        miAppInfo.setAppKey("5841750261034");
        miAppInfo.setCtx(ctx);
        return new MiAppEntry(miAppInfo);
    }

    static void waitMilinkChannel(MiLinkManager mgr) throws Exception {
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < CHANNEL_TIMEOUT_MS) {
            boolean logged = mgr.isMilinkLogined();
            if (!logged) {
                try {
                    Field f = findField(mgr.getClass(), "miLinkChannelClient");
                    f.setAccessible(true);
                    Object client = f.get(mgr);
                    Field af = findField(client.getClass(), "accountManager");
                    af.setAccessible(true);
                    Object am = af.get(client);
                    Object r = callNoArg(am, "milinkHasLogined");
                    if (r instanceof Boolean) logged = (Boolean) r;
                } catch (Throwable ignored) {}
            }
            if (logged) {
                System.err.println("[mio-bridge] milink channel logged in after " + (System.currentTimeMillis() - start) + "ms");
                return;
            }
            Thread.sleep(300L);
        }
        System.err.println("[mio-bridge] WARN milink channel login timeout after " + CHANNEL_TIMEOUT_MS + "ms, isMilinkLogined=" + mgr.isMilinkLogined());
    }

    public static void main(String[] args) {
        try { runMain(args); } catch (Throwable t) {
            t.printStackTrace(System.err);
            System.out.println("MIO_RESULT_JSON:{\"ok\":false,\"fatal\":\"" + esc(String.valueOf(t)) + "\"}");
            System.out.flush();
            System.exit(10);
        }
    }

    static void runMain(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "ping";
        Context ctx = initEnv();
        MiLinkManager mgr = MiLinkManager.getInstance();
        waitMilinkChannel(mgr);

        if ("ping".equals(mode)) {
            System.out.println("MIO_RESULT_JSON:{\"ok\":true,\"milinkLogined\":" + mgr.isMilinkLogined() + "}");
            System.out.flush();
            System.exit(0);
            return;
        }

        long uid = 0;
        String serviceToken = null;
        String nickname = "";

        if ("login".equals(mode)) {
            String code = args[1];
            try {
                com.xiaomi.gamecenter.sdk.milink.MilinkSdkInitReq initReq = new com.xiaomi.gamecenter.sdk.milink.MilinkSdkInitReq(ctx, appEntry(ctx));
                Object initRsp = initReq.a();
                System.err.println("[mio-bridge] sdk init (milink) rsp=" + (initRsp != null ? initRsp.toString().replace('\n', ' ') : "null"));
            } catch (Throwable ie) {
                System.err.println("[mio-bridge] sdk init exception: " + ie);
            }
            MilinkLoginForThirdAccount loginReq = new MilinkLoginForThirdAccount(ctx, 4, code, null, null, true, appEntry(ctx));
            Object rsp = loginReq.a();
            if (rsp == null) {
                System.out.println("MIO_RESULT_JSON:{\"ok\":false,\"stage\":\"oauth_login\",\"error\":\"null response (timeout or milink not ready)\"}");
                System.out.flush(); System.exit(2);
            }
            int retCode = ((Number) callNoArg(rsp, "getRetCode")).intValue();
            if (retCode != 0) {
                System.out.println("MIO_RESULT_JSON:{\"ok\":false,\"stage\":\"oauth_login\",\"retCode\":" + retCode + ",\"msg\":\"" + esc(rsp.toString()) + "\"}");
                System.out.flush(); System.exit(3);
            }
            uid = ((Number) callNoArg(rsp, "getUuid")).longValue();
            serviceToken = String.valueOf(callNoArg(rsp, "getServiceToken"));
            Object nn = callNoArg(rsp, "getNickname");
            nickname = nn != null ? String.valueOf(nn) : "";
        } else if ("session".equals(mode)) {
            uid = Long.parseLong(args[1]);
            serviceToken = args[2];
        }

        org.xiaomi.gamecenter.milink.msg.LoginProto.GetLoginAppAccountReq reqMsg =
            org.xiaomi.gamecenter.milink.msg.LoginProto.GetLoginAppAccountReq.newBuilder()
                .setFuid(uid)
                .setDevAppId(appEntry(ctx).getNewAppId())
                .setToke(serviceToken)
                .setSdkVersion("SDK_MI_SP_3.2.8.2")
                .setImei("")
                .setImeiMd5("d41d8cd98f00b204e9800998ecf8427e")
                .setChannel("migamecenter")
                .setCurrentChannel("migamecenter")
                .setFirstChannel("migamecenter")
                .setUa("Android")
                .setOaid("")
                .build();
        com.mi.milink.sdk.aidl.PacketData pd = new com.mi.milink.sdk.aidl.PacketData();
        pd.setCommand("gamesdk.account.getloginappaccount.v2");
        pd.setData(reqMsg.toByteArray());
        com.mi.milink.sdk.aidl.PacketData respPd = (com.mi.milink.sdk.aidl.PacketData) mgr.sendDataByChannel(pd);
        if (respPd == null || respPd.getData() == null) {
            System.out.println("MIO_RESULT_JSON:{\"ok\":false,\"stage\":\"get_session\",\"retCode\":-1,\"msg\":\"null response\"}");
            System.out.flush(); System.exit(4);
        }
        org.xiaomi.gamecenter.milink.msg.LoginProto.GetLoginAppAccountRsp grsp =
            org.xiaomi.gamecenter.milink.msg.LoginProto.GetLoginAppAccountRsp.parseFrom(respPd.getData());
        int gcode = grsp.getRetCode();
        String session = grsp.getSession();
        String errMsg = grsp.getErrMsg();
        String appAccountId = String.valueOf(grsp.getAppAccountId());
        if ((gcode == 200 || gcode == 8003) && session != null && !session.isEmpty()) {
            String out = "{\"ok\":true,\"uid\":\"" + uid + "\",\"serviceToken\":\"" + esc(serviceToken) + "\",\"session\":\"" + esc(session) + "\",\"appAccountId\":\"" + appAccountId + "\",\"nickname\":\"" + esc(nickname) + "\"}";
            System.out.println("MIO_RESULT_JSON:" + out);
            System.out.flush();
            System.exit(0);
        } else {
            System.out.println("MIO_RESULT_JSON:{\"ok\":false,\"stage\":\"get_session\",\"retCode\":" + gcode + ",\"msg\":\"" + esc(errMsg != null ? errMsg : grsp.toString()) + "\"}");
            System.out.flush();
            System.exit(5);
        }
    }
}
