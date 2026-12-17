package app.tempo.gym;
import android.appwidget.*;
import android.content.Context;

public final class TodayWidget extends AppWidgetProvider {
    @Override public void onDisabled(Context c) { Companion.refreshWidgets(c); }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids) {
        Companion.refreshWidgets(c);
    }
}
