package tv.orbit.home;

/** A place to look at. Those with a cut-out have a ridge line the clock can stand behind. */
final class Scene {
    final String id, name; final boolean cut; final int top, size;
    private Scene(String id, String name, boolean cut, int top, int size) { this.id = id; this.name = name; this.cut = cut; this.top = top; this.size = size; }

    /** Seen from orbit: these get shooting stars. */
    boolean space() { return "sunset aurora delhi himalaya".contains(id); }

    static final Scene[] ALL = {
        new Scene("sunset", "Space: sunset from orbit", false, 116, 230), new Scene("delhi", "Space: Delhi at night", false, 116, 230),
        new Scene("aurora", "Space: northern lights", false, 116, 230), new Scene("himalaya", "Space: the Himalayas", false, 116, 230),
        new Scene("dawn", "Rainforest dawn", true, 126, 250), new Scene("tahoe", "Lake Tahoe", true, 118, 226), new Scene("golden", "Golden hour", true, 146, 260),
        new Scene("night", "Night lake", false, 116, 230), new Scene("fog", "Fog", true, 122, 244), new Scene("water", "Waterline", false, 122, 230),
        new Scene("sea", "Sunset sea", true, 124, 240), new Scene("dubai", "Dubai", true, 138, 260), new Scene("nyc", "New York", true, 138, 268)};

    static Scene of(String id) { for (Scene s : ALL) if (s.id.equals(id)) return s; return ALL[4]; }

    /** The scene for this hour, or fog when it is foggy outside. */
    static Scene now(int hour, int wx) {
        boolean day = hour >= 8 && hour < 17;
        if (day && (wx == 45 || wx == 48)) return of("fog");
        return of(hour >= 5 && hour < 8 ? "dawn" : day ? "tahoe" : hour >= 17 && hour < 19 ? "golden" : "night");
    }
}
