package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Wire-all W2: datadepth/engines routes + pack inventory + exporter honesty. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataDepthWireTest {

    @Test public void routesRegisteredUnderAnalyse() {
        RouteRegistry.Route dd = RouteRegistry.route("datadepth");
        RouteRegistry.Route en = RouteRegistry.route("engines");
        assertEquals("analysehome", dd.parent);
        assertEquals("analyse", dd.tab);
        assertTrue(dd.restorable);
        assertEquals("analysehome", en.parent);
        assertTrue(en.restorable);
    }

    @Test public void inventoryCounts() {
        assertEquals(22, DataDepthModel.GUIDED);
        assertEquals(7, DataDepthModel.UNGUIDED);
        assertEquals(30, DataDepthModel.EXPLAINERS);
        assertEquals(26, DataDepthModel.EXAMPLES);
        assertEquals(19, DataDepthModel.ARTEFACTS);
        assertEquals(82, DataDepthModel.QUIZ);
        assertEquals(62, DataDepthModel.VOCABULARY);
        assertEquals(15, DataDepthModel.ENGINE_CARDS);
        for (String r : DataDepthModel.NEXT_ROUTES)
            assertTrue("route allowed+registered: " + r, DataDepthModel.routeAllowed(r));
        assertFalse(DataDepthModel.routeAllowed("no-such-route"));
        assertFalse(DataDepthModel.routeAllowed(null));
    }

    @Test public void exporterCarriesHonestyBlock() throws Exception {
        org.json.JSONObject root = new org.json.JSONObject(
                AnalysisExportBundle.build(null, null, "", ""));
        org.json.JSONObject honesty = root.getJSONObject("honesty");
        assertEquals("datadepth", honesty.getString("dataDepthRoute"));
        assertTrue(honesty.getString("exampleLabel").length() > 0);
        assertTrue(honesty.getJSONArray("depthExplainers").length() > 0);
    }
}
