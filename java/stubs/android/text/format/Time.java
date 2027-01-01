package android.text.format;
import java.util.Calendar;
public class Time {
    public int second, minute, hour, monthDay, month, year, weekDay, yearDay, gmtoff, isdst;
    public String timezone;
    public Time() { setToNow(); }
    public Time(String timezone) { this.timezone = timezone; setToNow(); }
    public void setToNow() { set(java.lang.System.currentTimeMillis()); }
    public void set(long millis) {
        Calendar c = Calendar.getInstance();
        if (timezone != null) c.setTimeZone(java.util.TimeZone.getTimeZone(timezone));
        c.setTimeInMillis(millis);
        year = c.get(Calendar.YEAR); month = c.get(Calendar.MONTH); monthDay = c.get(Calendar.DAY_OF_MONTH);
        hour = c.get(Calendar.HOUR_OF_DAY); minute = c.get(Calendar.MINUTE); second = c.get(Calendar.SECOND);
    }
    public long toMillis(boolean ignoreDst) {
        Calendar c = Calendar.getInstance();
        c.clear(); c.set(year, month, monthDay, hour, minute, second);
        return c.getTimeInMillis();
    }
    public String format(String fmt) {
        if (fmt == null) return "";
        Calendar c = Calendar.getInstance(); c.set(year, month, monthDay, hour, minute, second);
        return new java.text.SimpleDateFormat(fmt).format(c.getTime());
    }
    public String format2445() { return String.format("%04d%02d%02dT%02d%02d%02d", year, month + 1, monthDay, hour, minute, second); }
}
