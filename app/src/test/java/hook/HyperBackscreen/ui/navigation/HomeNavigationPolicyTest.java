package hook.HyperBackscreen.ui.navigation;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HomeNavigationPolicyTest {
    @Test
    public void mainTabsExposeHomeFunctionAndAbout() {
        assertArrayEquals(
                new HomeNavigationPolicy.Tab[]{
                        HomeNavigationPolicy.Tab.HOME,
                        HomeNavigationPolicy.Tab.FUNCTION,
                        HomeNavigationPolicy.Tab.ABOUT
                },
                HomeNavigationPolicy.mainTabs());
    }

    @Test
    public void topActionIsRestartOnHomeAndFunctionAndSettingsOnAbout() {
        assertEquals(
                HomeNavigationPolicy.TopAction.RESTART,
                HomeNavigationPolicy.topActionFor(HomeNavigationPolicy.Tab.HOME));
        assertEquals(
                HomeNavigationPolicy.TopAction.RESTART,
                HomeNavigationPolicy.topActionFor(HomeNavigationPolicy.Tab.FUNCTION));
        assertEquals(
                HomeNavigationPolicy.TopAction.SETTINGS,
                HomeNavigationPolicy.topActionFor(HomeNavigationPolicy.Tab.ABOUT));
    }

    @Test
    public void floatingBottomBarUsesCompactTabWidth() {
        assertEquals(80, HomeNavigationPolicy.floatingBottomBarItemMinWidthDp());
    }

    @Test
    public void overlappingBottomInsetsUseTheLargestObstruction() {
        assertEquals(0, HomeNavigationPolicy.bottomInsetPx(0, 0, 0));
        assertEquals(120, HomeNavigationPolicy.bottomInsetPx(120, 0, 0));
        assertEquals(300, HomeNavigationPolicy.bottomInsetPx(120, 0, 300));
        assertEquals(900, HomeNavigationPolicy.bottomInsetPx(120, 900, 300));
    }
}
