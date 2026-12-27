package app.tempo.gym;

import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class RoutineTest {
    private final LocalDate day=LocalDate.of(2026,12,14);
    private final ZoneId zone=ZoneId.of("Asia/Kolkata");
    private final Training t=new Training();
    private void history(int... hours) {
        for(int i=0;i<hours.length;i++) t.add(day.minusWeeks(i+1),LocalTime.of(hours[i],0),60);
    }
    private long ms(LocalDate date,int hour) {return date.atTime(hour,0).atZone(zone).toInstant().toEpochMilli();}
    private Routine.Window window(int hour,boolean fallback,long override,long open) {
        return new Routine.Window(day.atTime(hour,0).atZone(zone),t,fallback,override,open);
    }
    @Test public void fallbackIsOptInAndDoesNotOpenRestDays() {
        history(18,18);
        assertTrue(window(9,true,0,0).active);
        assertFalse(window(9,false,0,0).active);
        assertEquals(0,window(9,false,0,0).boundary);
        t.from=day;
        t.slots=new String[]{"","Pull","","","","",""};
        assertFalse(window(9,true,0,0).active);
        assertEquals(ms(day.plusDays(1),0),window(9,true,0,0).boundary);
        assertTrue(window(9,true,ms(day,12),0).active);
    }
    @Test public void learnedWindowAndSessionOverrun() {
        history(18,18,18);
        assertEquals(ms(day,17),window(10,false,0,0).boundary);
        assertTrue(window(17,false,0,0).active);
        assertEquals(ms(day,21),window(19,false,0,0).boundary);
        assertFalse(window(21,false,0,0).active);
        assertEquals(ms(day.plusDays(1),2),window(21,false,0,ms(day,20)).boundary);
        assertFalse(window(23,false,0,ms(day,17)).active);
    }
    @Test public void completedWorkoutLeavesRoomForAnExplicitSecondSession() {
        history(18,18,18);
        t.add(day,LocalTime.of(18,0),50);
        ZonedDateTime now=day.atTime(19,0).atZone(zone);
        assertFalse(new Routine.Window(now,t,true,0,0,day.toString()).active);
        assertTrue(new Routine.Window(now,t,true,ms(day,22),0,day.toString()).active);
    }
    @Test public void lateNightAndEarlyMorningWindowsSpillAcrossDays() {
        history(23,23,23);
        Routine.Window after=new Routine.Window(day.plusDays(1).atTime(1,0).atZone(zone),t,false,0,0);
        assertTrue(after.active);
        assertEquals(ms(day.plusDays(1),2),after.boundary);
        for(int n=1;n<=3;n++) t.add(day.minusWeeks(n),LocalTime.of(0,30),70);
        Routine.Window before=new Routine.Window(day.minusDays(1).atTime(23,45).atZone(zone),t,false,0,0);
        assertTrue(before.active);
        assertEquals(ms(day,3)+30*VisitRule.MINUTE,before.boundary);
    }
    @Test public void mixedShiftsAreNotAveragedAndSustainedChangesWin() {
        history(7,19,7,19,7,19);
        assertNull(Routine.predict(t,day).arrival);
        t.add(day.minusWeeks(2),LocalTime.of(7,0),50);
        assertEquals(LocalTime.of(7,0),Routine.predict(t,day).arrival);
    }
    @Test public void skipsOldHistoryDuplicatesAndEstimatedLengths() {
        history(17,18);
        t.add(day.minusWeeks(13),LocalTime.NOON,60);
        t.add(day.minusWeeks(2),LocalTime.of(21,0),90);
        assertNull(Routine.predict(t,day).arrival);
        t.add(day.minusWeeks(3),LocalTime.of(18,0),20,true);
        Routine.Day d=Routine.predict(t,day);
        assertEquals(60,d.average);
        assertEquals(3,d.count);
        assertEquals(ms(day,16),d.start(zone).toInstant().toEpochMilli());
        assertEquals(ms(day,22),d.end(zone).toInstant().toEpochMilli());
    }
    @Test public void fallBackAndSpringForwardPreserveWindowLength() {
        ZoneId ny=ZoneId.of("America/New_York");
        for(LocalDate sunday:new LocalDate[]{LocalDate.of(2026,3,8),LocalDate.of(2026,11,1)}) {
            for(int i=1;i<=3;i++) t.add(sunday.minusWeeks(i),LocalTime.of(1,30),60);
            Routine.Day d=Routine.predict(t,sunday);
            assertEquals(240,Duration.between(d.start(ny),d.end(ny)).toMinutes());
        }
    }
    @Test public void lateNudgeRespectsQuietHoursAndAttendance() {
        history(18,18,18);
        t.adaptive=t.late=true;
        assertEquals(LocalTime.of(18,45),t.reminderTime(day));
        t.quietFrom=LocalTime.of(19,0);
        t.quietTo=LocalTime.of(7,0);
        assertTrue(t.quiet(LocalTime.MIDNIGHT));
        assertFalse(t.quiet(t.quietTo));
        assertFalse(t.due(day.atTime(19,1).atZone(zone),ms(day,18)+45*VisitRule.MINUTE,""));
        t.quietFrom=LocalTime.of(18,30);
        assertEquals("Quiet hours",t.skipReason(day,""));
        t.add(day,LocalTime.of(18,0),55);
        assertFalse(t.shouldRemind(day));
    }
}
