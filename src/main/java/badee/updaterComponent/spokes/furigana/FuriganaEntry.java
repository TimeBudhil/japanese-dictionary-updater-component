package badee.updaterComponent.spokes.furigana;

import java.util.ArrayList;
import java.util.List;

/**
 * One JmdictFurigana line: a writing, its reading and the writing cut into ordered
 * segments. {@code reading} of a segment is null when that run has none to show.
 */
public record FuriganaEntry(String writing, String reading, List<Segment> segments) {

	public record Segment(String text, String reading) {
	}

	/**
	 * Parses {@code text|reading|0-1:にほん;2:ご}. Each {@code from[-to]:kana} gives the
	 * kanji run at those character indexes (inclusive) its kana; characters between
	 * runs become segments without a reading. Returns null for a malformed line.
	 */
	public static FuriganaEntry parse(String line) {
		String[] parts = line.split("\\|", -1);
		if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty()) {
			return null;
		}
		String writing = parts[0];
		List<Segment> segments = new ArrayList<>();
		int next = 0;
		if (!parts[2].isBlank()) {
			for (String ruby : parts[2].split(";")) {
				int colon = ruby.indexOf(':');
				if (colon < 0) {
					return null;
				}
				String range = ruby.substring(0, colon);
				int dash = range.indexOf('-');
				try {
					int from = Integer.parseInt(dash < 0 ? range : range.substring(0, dash));
					int to = dash < 0 ? from : Integer.parseInt(range.substring(dash + 1));
					if (from < next || to < from || to >= writing.length()) {
						return null;
					}
					if (from > next) {
						segments.add(new Segment(writing.substring(next, from), null));
					}
					segments.add(new Segment(writing.substring(from, to + 1), ruby.substring(colon + 1)));
					next = to + 1;
				} catch (NumberFormatException e) {
					return null;
				}
			}
		}
		if (next < writing.length()) {
			segments.add(new Segment(writing.substring(next), null));
		}
		return new FuriganaEntry(writing, parts[1], List.copyOf(segments));
	}
}
