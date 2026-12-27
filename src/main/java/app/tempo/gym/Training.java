package app.tempo.gym;

import java.time.*;
import java.util.*;

// Calendar math shared by notifications and the two Android widgets.
final class Training {
    final NavigableMap<LocalDate,LocalTime> days=new TreeMap<>();
    final Map<LocalDate,Integer> durations=new HashMap<>();
    int goal=4,total;
    LocalDate from;
    String[] slots=new String[7];
    boolean carry,adaptive;
    int offset;
    LocalTime fallback=LocalTime.of(17,30);
    LocalTime quietFrom,quietTo;
    boolean late,weekly=true,comeback=true;

    void add(LocalDate day, LocalTime time, int minutes) {
        add(day,time,minutes,false);
    }
    void add(LocalDate day,LocalTime time,int minutes,boolean estimated) {
        if(!days.containsKey(day) || time.isBefore(days.get(day))) {
            days.put(day,time);
            durations.remove(day);
            if(!estimated && minutes>0 && minutes<=360) durations.put(day,minutes);
        }
        total+=minutes;
    }
    int weekCount(LocalDate day) {
        return days.subMap(day.with(DayOfWeek.MONDAY),true,day,true).size();
    }
    private String slot(LocalDate d) {return slots[d.getDayOfWeek().getValue()-1];}
    // null denotes no split, empty string denotes a planned rest day.
    boolean rest(LocalDate day) {
        if(from==null || day.isBefore(from) || !slot(day).isEmpty()) return false;
        for(String s:slots) if(!s.isEmpty()) return true;
        return false;
    }
    String workout(LocalDate day) {
        if(from==null || day.isBefore(from)) return null;
        List<String> queue=new ArrayList<>();
        for(String s:slots) if(!s.isEmpty()) queue.add(s);
        if(queue.isEmpty()) return null;
        if(!carry || slot(day).isEmpty()) return slot(day);
        int position=offset%queue.size();
        for(LocalDate d:days.subMap(from,true,day,false).keySet())
            if(!slot(d).isEmpty()) position++;
        return queue.get(position%queue.size());
    }
    boolean shouldRemind(LocalDate day) {
        if(days.containsKey(day) || weekCount(day)>=goal) return false;
        return !rest(day);
    }
    String weekRemaining(LocalDate today) {
        if(weekCount(today)>=goal) return "Goal reached!";
        int open=0;
        boolean planned=workout(today)!=null;
        for(int i=0;i<8-today.getDayOfWeek().getValue();i++) {
            LocalDate d=today.plusDays(i);
            if(!days.containsKey(d) && (!planned || !slot(d).isEmpty())) open++;
        }
        return (open==0?"No":Integer.toString(open))+(planned?" training":"")+(open==1?" day left":" days left");
    }
    static ZonedDateTime nextWidgetChange(ZonedDateTime now,boolean daily,boolean weekly) {
        if(!daily && !weekly) return null;
        LocalDate day=now.toLocalDate();
        // Both widgets change at midnight, even if no visit was recorded.
        return day.plusDays(1).atStartOfDay(now.getZone());
    }
    LocalTime reminderTime(LocalDate day) {
        if(!adaptive) return fallback;
        LocalTime start=Routine.predict(this,day).arrival;
        if(start==null) return fallback;
        int minute=start.toSecondOfDay()/60+(late?45:-30);
        return LocalTime.ofSecondOfDay(Math.min(1439,Math.max(0,minute))*60L);
    }
    boolean quiet(LocalTime at) {
        if(quietFrom==null || quietTo==null || quietFrom.equals(quietTo)) return false;
        return quietFrom.isBefore(quietTo)?!at.isBefore(quietFrom) && at.isBefore(quietTo)
            :!at.isBefore(quietFrom) || at.isBefore(quietTo);
    }
    ZonedDateTime next(ZonedDateTime now,String lastSent) {
        for(int n=0;n<=14;n++) {
            LocalDate d=now.toLocalDate().plusDays(n);
            if(!shouldRemind(d) || d.toString().equals(lastSent)) continue;
            ZonedDateTime at=d.atTime(reminderTime(d)).atZone(now.getZone());
            if(at.isAfter(now) && !quiet(at.toLocalTime())) return at;
        }
        return null;
    }
    // Only catch up an alarm actually armed for this schedule. Enabling
    // reminders after today's time should never create a retroactive alert.
    boolean due(ZonedDateTime now,long armed,String sent) {
        LocalDate day=now.toLocalDate();
        if(armed<=0 || day.toString().equals(sent) || !shouldRemind(day) ||
                quiet(now.toLocalTime()) || quiet(reminderTime(day))) return false;
        long planned=day.atTime(reminderTime(day)).atZone(now.getZone()).toInstant().toEpochMilli();
        long delay=now.toInstant().toEpochMilli()-armed;
        return armed==planned && delay>=0 && delay<=90*60*1000L;
    }
    String skipReason(LocalDate day,String sent) {
        if(days.containsKey(day)) return "Visit recorded today";
        if(day.toString().equals(sent)) return "Already sent today";
        if(weekCount(day)>=goal) return "Weekly goal reached";
        if(!shouldRemind(day)) return "Rest day";
        if(quiet(reminderTime(day))) return "Quiet hours";
        return "";
    }
    String message(LocalDate day) {
        String name=workout(day);
        String title=name==null?"Gym day":name+" day";
        LocalDate previous=days.lowerKey(day);
        if(comeback && previous!=null && previous.plusDays(7).isBefore(day)) return title+" · Ready for a comeback?";
        LocalTime arrival=adaptive?Routine.predict(this,day).arrival:null;
        if(arrival!=null && late) return title+" · Still planning to train today?";
        if(arrival!=null) title+=" · Usual start "+arrival;
        if(!weekly) return title+" · Ready to train?";
        int remaining=goal-weekCount(day);
        return title+" · "+(remaining==1?"One more visit to reach your weekly goal.":weekRemaining(day)+" this week.");
    }
    int nextHours() {
        for(int n:new int[]{10,25,50,100,250,500}) if(total<60*n) return n;
        return (total/30000+1)*500;
    }
}
