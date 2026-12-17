package app.tempo.gym;

import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrainingTest {
    private final LocalDate monday=LocalDate.of(2026,12,14);
    private final Training t=new Training();
    private void split() {
        t.from=monday;
        t.slots=new String[]{"Push","Pull","Legs","","","",""};
    }
    @Test public void carryFollowsAttendedTrainingDaysOnly() {
        split();
        t.carry=true;
        t.add(monday,LocalTime.NOON,45);
        t.add(monday,LocalTime.of(18,0),55);
        t.add(monday.plusDays(4),LocalTime.NOON,60);
        assertEquals("Pull",t.workout(monday.plusWeeks(1)));
        assertEquals(2,t.weekCount(monday.plusDays(4)));
        assertEquals(160,t.total);
        t.carry=false;
        assertEquals("Push",t.workout(monday.plusWeeks(1)));
    }
    @Test public void remindersRespectRestAttendanceAndGoal() {
        split();
        assertFalse(t.shouldRemind(monday.plusDays(4)));
        assertTrue(t.shouldRemind(monday));
        t.add(monday,LocalTime.NOON,35);
        assertFalse(t.shouldRemind(monday));
        t.goal=1;
        assertFalse(t.shouldRemind(monday.plusDays(1)));
        assertTrue(t.shouldRemind(monday.plusWeeks(1)));
    }
    @Test public void adaptiveUsesSameWeekdayMedianAndFallback() {
        t.adaptive=true;
        t.add(monday.minusWeeks(1),LocalTime.of(18,0),60);
        t.add(monday.minusWeeks(2),LocalTime.of(19,0),60);
        assertEquals(t.fallback,t.reminderTime(monday));
        t.add(monday.minusWeeks(3),LocalTime.of(18,40),60);
        assertEquals(LocalTime.of(18,10),t.reminderTime(monday));
        assertEquals(t.fallback,t.reminderTime(monday.plusDays(1)));
    }
    @Test public void alarmsAreNeverResentOnSameDay() {
        split();
        ZonedDateTime now=monday.atStartOfDay(ZoneId.of("Asia/Kolkata"));
        assertEquals(monday.plusDays(1),t.next(now,monday.toString()).toLocalDate());
        assertEquals(monday.plusWeeks(1),t.next(now.plusDays(2).plusHours(20),"").toLocalDate());
    }
    @Test public void delayedAlarmRequiresAnEligibleUnsentDayAndAnUnchangedSchedule() {
        split();
        ZonedDateTime at=monday.atTime(t.fallback).atZone(ZoneId.of("Asia/Kolkata"));
        long armed=at.toInstant().toEpochMilli();
        assertFalse(t.due(at.minusSeconds(1),armed,""));
        assertTrue(t.due(at.plusMinutes(1),armed,""));
        assertTrue(t.due(at.plusMinutes(90),armed,""));
        assertFalse(t.due(at.plusMinutes(91),armed,""));
        assertFalse(t.due(at.plusMinutes(1),0,""));
        assertFalse(t.due(at,armed,monday.toString()));
        assertFalse(t.due(at.plusDays(1),armed,""));
        t.fallback=LocalTime.of(17,45);
        assertFalse(t.due(at.plusMinutes(20),armed,""));
        t.fallback=at.toLocalTime();
        t.add(monday,LocalTime.NOON,40);
        assertFalse(t.due(at,armed,""));
        assertEquals("Visit recorded today",t.skipReason(monday,""));
    }
    @Test public void comebackAndMilestone() {
        t.add(monday.minusDays(8),LocalTime.NOON,600);
        assertTrue(t.message(monday).contains("comeback"));
        assertEquals(25,t.nextHours());
    }
    @Test public void widgetsScheduleOnlyTheNextRelevantBoundary() {
        ZonedDateTime now=monday.atTime(9,15).atZone(ZoneId.of("Asia/Kolkata"));
        assertNull(Training.nextWidgetChange(now,false,false));
        assertEquals(now.toLocalDate().plusDays(1).atStartOfDay(now.getZone()),Training.nextWidgetChange(now,true,true));
        assertEquals(monday.plusDays(1),Training.nextWidgetChange(now,false,true).toLocalDate());
        assertEquals(monday.plusWeeks(1),Training.nextWidgetChange(now.plusDays(6),false,true).toLocalDate());
    }
    @Test public void weeklyWidgetCountsUnvisitedTrainingDatesThroughSunday() {
        t.from=monday;
        t.slots=new String[]{"Push","Pull","Legs","Push","Pull","Legs",""};
        t.goal=6;
        LocalDate thursday=monday.plusDays(3);
        assertEquals("3 training days left",t.weekRemaining(thursday));
        t.add(thursday,LocalTime.NOON,87);
        assertEquals("2 training days left",t.weekRemaining(thursday));
        assertTrue(t.message(thursday.plusDays(1)).contains("2 training days left"));
        assertEquals("1 training day left",t.weekRemaining(monday.plusDays(5)));
        assertEquals("No training days left",t.weekRemaining(monday.plusDays(6)));
        t.goal=1;
        assertEquals("Goal reached!",t.weekRemaining(thursday));
    }
    @Test public void widgetRolloverFollowsLocalMidnightAcrossDst() {
        ZonedDateTime start=LocalDate.of(2026,3,8).atStartOfDay(ZoneId.of("America/New_York"));
        ZonedDateTime next=Training.nextWidgetChange(start,true,false);
        assertEquals(23,Duration.between(start,next).toHours());
        assertEquals(LocalTime.MIDNIGHT,next.toLocalTime());
    }
    @Test public void remindersSkipRestDaysEvenWithCarriedWorkouts() {
        split();
        t.carry=true;
        assertFalse(t.shouldRemind(monday.plusDays(4)));
        assertTrue(t.shouldRemind(monday.plusWeeks(1)));
        t.slots=new String[]{"","","","","","",""};
        assertTrue(t.shouldRemind(monday.plusDays(4)));
    }
}
