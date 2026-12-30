import com.pitchcraft.coach.tracking.IdsseParser;
import java.io.*;
public class IdsseCheck {
  public static void main(String[] a) throws Exception {
    IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(
        new String(java.nio.file.Files.readAllBytes(new File(a[0]).toPath()), "UTF-8"));
    System.out.println("players=" + meta.playersByPersonId.size() + " home=" + meta.homeTeamId + " away=" + meta.awayTeamId);
    try (InputStream in = new FileInputStream(a[1])) {
      IdsseParser.PositionsResult r = IdsseParser.parsePositions(in, meta, 10000L, Long.MAX_VALUE, 100000);
      System.out.println("frames=" + r.frames.size() + " truncated=" + r.truncated);
      if (!r.frames.isEmpty()) {
        com.pitchcraft.coach.tracking.TrackingFrame f = r.frames.get(0);
        System.out.println("first frameIndex=" + f.frameIndex + " t=" + f.timeSeconds + " players=" + f.players.size() + " ball=" + (f.ball != null));
        System.out.println("sample player=" + f.players.values().iterator().next());
      }
    }
  }
}
