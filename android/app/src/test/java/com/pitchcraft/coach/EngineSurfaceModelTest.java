package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Engine surfacing (fix-all lane 3): every API entered, refusals honest. */
public class EngineSurfaceModelTest {

    @Test public void inventoryCoversEveryEngineApi() {
        StringBuilder all = new StringBuilder();
        for (String[] row : EngineSurfaceModel.INVENTORY) {
            assertEquals(2, row.length);
            assertFalse(row[1].trim().isEmpty());
            all.append(row[0]).append('\n');
        }
        for (String api : new String[]{"analyse", "halfTimeReport", "profile",
                "roleFit", "similar", "trajectory", "idpNextStep", "forecast",
                "calibrate", "developmentForecast", "loadRead", "weekLoad",
                "microcycleTargets", "selectDrills", "ladder", "dJugendViolations",
                "nextSteps", "gameModelGaps", "oppositionPlan",
                "halfTimeAdjustments", "coachKContextPack"})
            assertTrue("inventory names " + api, all.toString().contains(api));
    }

    @Test public void emptyInputsRefuseHonestlyWithRoutes() {
        List<EngineSurfaceModel.Section> sections =
                EngineSurfaceModel.build(new EngineSurfaceModel.Inputs());
        assertEquals(6, sections.size()); // synthesis triage + five engines
        List<EngineInsight> insights = new ArrayList<>();
        for (EngineSurfaceModel.Section s : sections) {
            assertFalse(s.lines(false).isEmpty());
            assertFalse(s.lines(true).isEmpty());
            assertFalse("route on, no dead end", s.route.trim().isEmpty());
            assertTrue(RouteRegistry.route(s.route) != null
                    || "players".equals(s.route) || "session".equals(s.route));
            insights.add(s.insight);
        }
        assertTrue("envelope complete", EngineInsight.audit(insights).isEmpty());
        String all = sections.toString();
        assertFalse(sections.get(0).lines(false).isEmpty());
        assertTrue(sections.get(3).lines(false).toString()
                .contains("Calibration not readable"));
        assertTrue(sections.get(3).lines(false).toString()
                .contains("Forecast withheld"));
    }

    @Test public void trackingHonestyLinesBothLanguages() {
        for (TrackingHonestyLabel.Kind k : TrackingHonestyLabel.Kind.values()) {
            assertEquals(3, TrackingHonestyLabel.lines(k, false).length);
            assertEquals(3, TrackingHonestyLabel.lines(k, true).length);
            for (String line : TrackingHonestyLabel.lines(k, false))
                assertFalse(line.trim().isEmpty());
        }
    }
}
