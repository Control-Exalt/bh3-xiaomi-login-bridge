package android.os;
public class Message {
    public int what, arg1, arg2;
    public Object obj;
    public Handler target;
    public Message() {}
    public Message(int what) { this.what = what; }
    public static Message obtain() { return new Message(); }
    public static Message obtain(Handler target) { Message m = new Message(); m.target = target; return m; }
    public static Message obtain(Handler target, int what) { Message m = obtain(target); m.what = what; return m; }
    public static Message obtain(Handler target, int what, Object obj) { Message m = obtain(target, what); m.obj = obj; return m; }
    public static Message obtain(Handler target, int what, int arg1, int arg2) { Message m = obtain(target, what); m.arg1 = arg1; m.arg2 = arg2; return m; }
    public static Message obtain(Handler target, int what, int arg1, int arg2, Object obj) { Message m = obtain(target, what, arg1, arg2); m.obj = obj; return m; }
    public static Message obtain(Message orig) { Message m = new Message(orig.what); m.arg1 = orig.arg1; m.arg2 = orig.arg2; m.obj = orig.obj; m.target = orig.target; return m; }
    public void sendToTarget() { if (target != null) target.sendMessage(this); }
    public void recycle() {}
    public Bundle getData() { return new Bundle(); }
}
