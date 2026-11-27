package app.larptok.extension.hub;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import app.larptok.extension.LarptokSettings;
import app.larptok.extension.badge.FakeVerifiedBadge;

/** The Hub's start page: Logs, Info, then the (still empty) mod list. */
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
        list.addView(ui.switchRow("Verified-Haken", "Blaues Badge auf deinem eigenen Profil. Wirkt nach einem Neustart von TikTok.",
                FakeVerifiedBadge.enabled(), new android.widget.CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(android.widget.CompoundButton button, boolean on) {
                        LarptokSettings.set(LarptokSettings.FAKE_VERIFIED, on);
                    }
                }));
        list.addView(ui.row(VideoLarpPage.TITLE, "Likes, Kommentare, Speicherungen, Shares und Caption",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        LarptokHub.openPage(activity, LarptokHubActivity.PAGE_VIDEO_LARP);
                    }
                }));

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        return scroll;
    }
}
