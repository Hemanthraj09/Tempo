package app.tempo.gym;

// The geofence may deliver DWELL without ENTER, or EXIT without a prior DWELL.
// Keep a confirmed record even when a later exit is lost.
final class VisitRule {
    static final int ENTER=1, EXIT=2, DWELL=4;
    static final long MINUTE=60000L;
    static final long MAX=6*60*MINUTE;
    long start;
    boolean confirmed;
    VisitRule(long start, boolean confirmed) {
        this.start=start;
        this.confirmed=confirmed;
    }
    // Returns minutes to upsert, or zero for no change.
    int transition(int event,long now,int minimum) {
        if (start>now || now-start>MAX) {start=0; confirmed=false;}
        // Reset start on a fresh ENTER while unconfirmed so a missed short-pass
        // EXIT cannot inflate a later visit within the MAX window.
        if (event==ENTER && !confirmed) start=now;
        if (event==DWELL && !confirmed) {
            if (start==0 || now-start<minimum*MINUTE) start=now-minimum*MINUTE;
            confirmed=true;
            return minimum;
        }
        if (event==EXIT && start!=0 && now-start>=minimum*MINUTE)
            return (int)((now-start)/MINUTE);
        return 0;
    }
}
