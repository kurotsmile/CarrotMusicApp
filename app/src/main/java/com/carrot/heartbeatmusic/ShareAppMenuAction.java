package com.carrot.heartbeatmusic;

public class ShareAppMenuAction implements MusicMenuAction {
    @Override
    public String title() {
        return "Share App";
    }

    @Override
    public String subtitle() {
        return "Share Heartbeat Music with friends";
    }

    @Override
    public int iconRes() {
        return R.drawable.share_app;
    }

    @Override
    public void open(MainActivity activity) {
        activity.shareApp();
    }
}
