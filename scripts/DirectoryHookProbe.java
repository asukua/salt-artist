import dev.saltartist.hook.HookTargets;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Objects;

/** Isolated host-locator check: never registers hooks or starts SPW. Run with the local host JAR on the classpath. */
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
                caller, HookTargets.INSTANCE.getARTIST_AVATAR_PARAMS()));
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
        System.out.println("PASS");
    }
}
