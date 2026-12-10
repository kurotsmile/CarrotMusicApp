package com.carrot.heartbeatmusic;

public class OtherApplicationsMenuAction implements MusicMenuAction {
    @Override
    public String title() {
        return "Other applications";
    }

    @Override
    public String subtitle() {
        return "Explore more apps from Carrot";
    }

    @Override
    public int iconRes() {
        return R.drawable.other_app;
    }

    @Override
    public void open(MainActivity activity) {
        activity.showOtherApplicationsDialog(title(), iconRes());
    }
}
