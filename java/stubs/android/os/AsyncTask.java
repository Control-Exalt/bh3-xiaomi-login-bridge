package android.os;
import java.util.concurrent.*;
public abstract class AsyncTask<Params, Progress, Result> {
    public enum Status { PENDING, RUNNING, FINISHED }
    private Status status = Status.PENDING;
    public Status getStatus() { return status; }
    protected void onPreExecute() {}
    protected abstract Result doInBackground(Params... params);
    protected void onProgressUpdate(Progress... values) {}
    protected void onPostExecute(Result result) {}
    protected void onCancelled(Result result) {}
    public final AsyncTask<Params, Progress, Result> execute(Params... params) {
        status = Status.RUNNING;
        onPreExecute();
        Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }).submit(() -> {
            Result r = doInBackground(params);
            new Handler(Looper.getMainLooper()).post(() -> { status = Status.FINISHED; onPostExecute(r); });
            return r;
        });
        return this;
    }
}
