package app.tempo.gym;
import org.junit.Test;
import static org.junit.Assert.*;
import static app.tempo.gym.VisitRule.*;

public class VisitRuleTest {
    private final long arrival=1700000000000L;
    private final VisitRule rule=new VisitRule(0,false);
    private int at(int event,int minutes) {
        return rule.transition(event,arrival+minutes*MINUTE,20);
    }
    @Test public void driveBy() {
        assertEquals(0,at(ENTER,0));
        assertEquals(0,at(EXIT,19));
        assertFalse(rule.confirmed);
    }
    @Test public void exactThresholdWithoutDwell() {
        at(ENTER,0);
        assertEquals(20,at(EXIT,20));
    }
    @Test public void dwellUpdatesSameVisitOnExit() {
        at(ENTER,0);
        assertEquals(20,at(DWELL,20));
        assertTrue(rule.confirmed);
        assertEquals(0,at(DWELL,22));
        assertEquals(0,at(ENTER,26));
        assertEquals(54,at(EXIT,54));
        assertEquals(arrival,rule.start);
    }
    @Test public void dwellWithoutEnter() {
        assertEquals(20,at(DWELL,20));
        assertEquals(arrival,rule.start);
        assertEquals(42,at(EXIT,42));
    }
    @Test public void staleEntryDoesNotBecomeAnOvernightWorkout() {
        at(ENTER,0);
        assertEquals(0,at(EXIT,1440));
        assertEquals(0,rule.start);
    }
    @Test public void exitWithoutEntryIsIgnored() {
        assertEquals(0,at(EXIT,60));
    }
    @Test public void restoredAfterProcessRestart() {
        VisitRule resumed=new VisitRule(arrival,true);
        assertEquals(80,resumed.transition(EXIT,arrival+80*MINUTE,15));
    }
    @Test public void missedShortPassExitDoesNotInflateLaterVisit() {
        assertEquals(0,at(ENTER,0));
        // Short pass EXIT was missed; user returns 3 hours later.
        assertEquals(0,at(ENTER,180));
        assertEquals(20,at(DWELL,200));
        assertEquals(50,at(EXIT,230));
        assertEquals(arrival+180*MINUTE,rule.start);
    }
}
