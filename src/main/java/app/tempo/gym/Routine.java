package app.tempo.gym;

import java.time.*;
import java.util.*;

// Local wall-clock predictions. No coordinates or continuous location samples.
final class Routine {
    static final class Day {
        final LocalDate date;
        final boolean rest;
        int count,average,spread;
        LocalTime arrival;
        Day(LocalDate date,boolean rest){this.date=date;this.rest=rest;}
        ZonedDateTime start(ZoneId zone) {
            return date.atTime(arrival).atZone(zone).minusMinutes(60+spread);
        }
        ZonedDateTime end(ZoneId zone) {
            return date.atTime(arrival).atZone(zone).plusMinutes(Math.max(180,average+60)+spread);
        }
    }
    private static int median(List<Integer> times) {
        List<Integer> sorted=new ArrayList<>(times);
        Collections.sort(sorted);
        int n=sorted.size();
        return (sorted.get(n/2)+sorted.get((n-1)/2))/2;
    }
    static Day predict(Training t,LocalDate date) {
        Day day=new Day(date,t.rest(date));
        List<Integer> times=new ArrayList<>();
        int sum=0,n=0;
        for(int week=1;week<=12 && times.size()<8;week++) {
            LocalDate d=date.minusWeeks(week);
            LocalTime start=t.days.get(d);
            if(start==null) continue;
            times.add(start.toSecondOfDay()/60);
            Integer duration=t.durations.get(d);
            if(duration!=null){sum+=duration;n++;}
        }
        day.count=times.size();
        day.average=n==0?0:Math.round((float)sum/n);
        if(day.count<3) return day;
        // A sustained new habit can replace a once-stable old one. An isolated
        // outlier can't drag a split AM/PM schedule into a fictitious midday slot.
        int center=median(times);
        List<Integer> recent=times.subList(0,3);
        if(Collections.max(recent)-Collections.min(recent)<=60 &&
                Math.abs(median(recent)-center)>90) center=median(recent);
        int match=0;
        for(int i=0;i<times.size();i++) {
            int offset=Math.abs(times.get(i)-center);
            if(offset<=90){match++;day.spread=Math.max(day.spread,offset);}
            else if(i<2) return day;
        }
        if(match*4<times.size()*3 && Collections.max(recent)-Collections.min(recent)>60) return day;
        day.arrival=LocalTime.ofSecondOfDay(center*60L);
        return day;
    }
    static final class Window {
        boolean active;
        long boundary;
        Window(ZonedDateTime now,Training t,boolean fallback,long override,long open) {
            this(now,t,fallback,override,open,"");
        }
        Window(ZonedDateTime now,Training t,boolean fallback,long override,long open,String completed) {
            ZoneId zone=now.getZone();
            long ms=now.toInstant().toEpochMilli();
            long end=Math.max(override,open>0 && open<=ms?open+VisitRule.MAX:0);
            long next=Long.MAX_VALUE;
            for(int i=-1;i<=8;i++) {
                LocalDate date=now.toLocalDate().plusDays(i);
                if(date.toString().equals(completed) && t.days.containsKey(date)) continue;
                Day d=predict(t,date);
                if(d.rest || (d.arrival==null && !fallback)) continue;
                long a=(d.arrival==null?date.atStartOfDay(zone):d.start(zone)).toInstant().toEpochMilli();
                long b=(d.arrival==null?date.plusDays(1).atStartOfDay(zone):d.end(zone)).toInstant().toEpochMilli();
                if(b<=ms) continue;
                if(a<=ms) end=Math.max(end,b);
                else next=Math.min(next,a);
            }
            active=end>ms;
            // Recompute at the end, including for overlapping overnight windows.
            boundary=active?end:next==Long.MAX_VALUE?0:next;
        }
    }
}
