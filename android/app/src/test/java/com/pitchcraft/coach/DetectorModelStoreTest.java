package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import org.junit.Test;

public class DetectorModelStoreTest {

    @Test public void sha256KnownAnswer() throws Exception {
        File f = File.createTempFile("abc", ".bin");
        Files.write(f.toPath(), "abc".getBytes("UTF-8"));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", DetectorModelStore.sha256(f));
        f.delete();
    }

    @Test public void unconfiguredHostingNeverTouchesNetwork() throws Exception {
        File dir = Files.createTempDirectory("models").toFile();
        assertEquals(DetectorModelStore.State.NOT_CONFIGURED, DetectorModelStore.state(dir));
        assertEquals(DetectorModelStore.State.NOT_CONFIGURED, DetectorModelStore.download(dir, null));
    }

    @Test public void statusLineNeverClaimsDetectionRan() {
        for (DetectorModelStore.State s : DetectorModelStore.State.values()) {
            String line = DetectorModelStore.statusLine(s);
            assertTrue(line.startsWith("On-device detector:"));
            assertFalse(line.toLowerCase().contains("detected"));
        }
    }
}
