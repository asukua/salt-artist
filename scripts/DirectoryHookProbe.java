import dev.saltartist.bridge.ArtistDirectoryStateKt;
import dev.saltartist.bridge.NativeArtistRows;
import dev.saltartist.hook.HookTargets;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Objects;

/** Isolated host check using the local host JAR and compiled plugin. Never registers hooks or starts SPW. */
public final class DirectoryHookProbe {
    public static void main(String[] args) throws Exception {
        String version = args.length == 0 ? "1.19.2" : args[0];
        var host = Objects.requireNonNull(HookTargets.INSTANCE.forHost(version), "Unknown host: " + version);
        var targets = Objects.requireNonNull(host.getDirectory(), "No directory mapping for host: " + version);
        var type = Class.forName("com.xuncorp.voxzen.workshop.hooks.\u052A");
        Object locator = type.getField("\u037F").get(null);
        var method = type.getMethod("\u037F", String.class, String.class, List.class);
        var ui = type.getMethod("\u037F", String.class, String.class, String.class, List.class);

        Objects.requireNonNull(ui.invoke(locator, host.getArtistPageClass(), HookTargets.ARTIST_PAGE_METHOD,
            HookTargets.ARTIST_PAGE_CALLSITE, host.getArtistPageParams()));
        System.out.println("artist-page-unique-UI-call=PASS");
        for (String caller : List.of(host.getArtistPageClass(), targets.getItemClass())) {
            Objects.requireNonNull(ui.invoke(locator, host.getArtistAvatarClass(), HookTargets.ARTIST_AVATAR_METHOD,
                caller, host.getArtistAvatarParams()));
        }
        System.out.println("artist-avatar-callers=PASS");

        Objects.requireNonNull(method.invoke(locator, targets.getViewModelClass(), targets.getStateFlowMethod(), List.of()));
        var getter = Class.forName(targets.getViewModelClass(), false, type.getClassLoader()).getMethod(targets.getStateFlowMethod());
        if (getter.getReturnType() != kotlinx.coroutines.flow.StateFlow.class) throw new AssertionError("Wrong state-flow ABI");
        System.out.println("state-flow-getter-signature=PASS");
        Objects.requireNonNull(ui.invoke(locator, targets.getScreenClass(), HookTargets.ARTIST_PAGE_METHOD,
            HookTargets.ARTIST_PAGE_CALLSITE, List.of(targets.getViewModelClass())));
        System.out.println("navigation-unique-UI-call=PASS");
        Objects.requireNonNull(ui.invoke(locator, HookTargets.DIRECTORY_GRID_CLASS, HookTargets.DIRECTORY_GRID_METHOD,
            targets.getScreenClass(), targets.getGridParams()));
        System.out.println("directory-grid-unique-UI-call=PASS");
        try {
            ui.invoke(locator, targets.getScreenClass(), HookTargets.ARTIST_PAGE_METHOD, targets.getScreenClass(),
                List.of("androidx.compose.foundation.layout.BoxScope", targets.getReadyStateClass(), "androidx.compose.foundation.layout.PaddingValues"));
            throw new AssertionError("Old ambiguous call unexpectedly accepted; recheck host contract");
        } catch (InvocationTargetException error) {
            if (!(error.getCause() instanceof IllegalArgumentException) || !error.getCause().getMessage().contains("2 calls")) throw error;
            System.out.println("old-ambiguous-call-reproduced=PASS");
        }
        if (targets.getArtistWrapperClass() != null) checkWrappedArtists(targets);
        System.out.println("PASS");
    }

    private static void checkWrappedArtists(HookTargets.DirectoryTargets targets) throws Exception {
        var entity = Class.forName(HookTargets.ARTIST_ENTITY);
        var artist = entity.getConstructor(String.class, boolean.class, String.class, long.class, int.class,
            String.class, String.class, boolean.class, boolean.class)
            .newInstance("AC/DC", false, "cover.jpg", 0L, 0, "", "", true, false);
        var wrapper = Class.forName(targets.getArtistWrapperClass()).getConstructor(entity, long.class)
            .newInstance(artist, 3L);
        var rows = new NativeArtistRows(targets.getArtistWrapperClass());
        if (rows.entity(wrapper) != artist || rows.entity(artist) != null || rows.entity(null) != null)
            throw new AssertionError("Unexpected avatar entity");
        if (!rows.names(List.of(wrapper)).equals(List.of("AC/DC")))
            throw new AssertionError("Wrong batch artist names");

        var group = Class.forName("androidx.compose.ui.\u0E99").getConstructor(Object.class, List.class)
            .newInstance("A", List.of(wrapper));
        var ctor = Class.forName(targets.getReadyStateClass()).getConstructors()[0];
        var ready = ctor.newInstance(List.of(group), false, 1, ctor.getParameterTypes()[3].getEnumConstants()[0]);
        var artists = ArtistDirectoryStateKt.directoryArtistsFromState(ready, rows);
        var item = artists.getFirst();
        if (artists.size() != 1 || !"AC/DC".equals(item.getName()) || !"cover.jpg".equals(item.getCoverPath())
                || !item.getFavorite()) throw new AssertionError("Lost artist directory data");
        System.out.println("wrapped-avatar-batch-directory=PASS");
    }
}
