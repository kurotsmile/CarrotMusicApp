package com.carrot.heartbeatmusic;

public class RateMenuAction implements MusicMenuAction {
    @Override
    public String title() {
        return "Rate";
    }

    @Override
    public String subtitle() {
        return "Rate Heartbeat Music on Google Play";
    }

    @Override
    public int iconRes() {
        return R.drawable.star;
    }

    @Override
    public void open(MainActivity activity) {
        activity.showRatePromptFromMenu();
    }
}
