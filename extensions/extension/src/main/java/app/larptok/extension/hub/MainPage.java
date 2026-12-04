package app.larptok.extension.hub;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;


/** The Hub's start page: Logs, Info, the mods, tools, then customization. */
final class MainPage extends HubPage {
    static final String TITLE = "Larptok Hub";

    MainPage(LarptokHubActivity activity, Ui ui) {
        super(activity, ui);
    }

    @Override
    String title() {
        return TITLE;
    }

    @Override
    View content() {
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);

        list.addView(ui.row(LogsPage.TITLE, "Letzte Larptok-Meldungen und Abstürze", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                LarptokHub.openPage(activity, LarptokHubActivity.PAGE_LOGS);
            }
        }));
        list.addView(ui.row(InfoPage.TITLE, "Version, TikTok-Version, Lizenz", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                LarptokHub.openPage(activity, LarptokHubActivity.PAGE_INFO);
            }
        }));

        list.addView(ui.sectionHeader("Mods"));
        list.addView(ui.row(VerifiedPage.TITLE, "Verified-Haken für dich und andere Accounts, überall",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        LarptokHub.openPage(activity, LarptokHubActivity.PAGE_VERIFIED);
                    }
                }));
        list.addView(ui.row(VideoLarpPage.TITLE, "Likes, Kommentare, Speicherungen, Shares und Caption",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        LarptokHub.openPage(activity, LarptokHubActivity.PAGE_VIDEO_LARP);
                    }
                }));

        list.addView(ui.sectionHeader("Tools"));
        link(list, AdSkipperPage.TITLE, "Werbung im Feed automatisch überspringen",
                LarptokHubActivity.PAGE_AD_SKIPPER);
        link(list, SearchHistoryPage.TITLE, "Suchverlauf automatisch löschen",
                LarptokHubActivity.PAGE_SEARCH_HISTORY);

        list.addView(ui.sectionHeader("Customization"));
        link(list, EffectsPage.TITLE, "Schnee, Regen, Konfetti und mehr über der ganzen App",
                LarptokHubActivity.PAGE_EFFECTS);
        link(list, RailPage.TITLE, "Like, Kommentare, Teilen, Speichern und Folgen umsortieren",
                LarptokHubActivity.PAGE_RAIL);
        link(list, FontPage.TITLE, "TikToks Schrift ändern oder eigene Schriftdateien nutzen",
                LarptokHubActivity.PAGE_FONT);
        link(list, IconPage.TITLE, "Eigenes Icon für den Startbildschirm",
                LarptokHubActivity.PAGE_ICON);
        link(list, ProfileFxPage.TITLE, "Animierter Rahmen ums Profilbild und Effekte wie bei Discord Nitro",
                LarptokHubActivity.PAGE_PROFILE_FX);
        link(list, BackgroundPage.TITLE, "Farbe, Muster, Bild, GIF oder Video statt Weiß/Schwarz",
                LarptokHubActivity.PAGE_BACKGROUND);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        return scroll;
    }

    private void link(LinearLayout list, String title, String subtitle, final String page) {
        list.addView(ui.row(title, subtitle, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                LarptokHub.openPage(activity, page);
            }
        }));
    }
}
