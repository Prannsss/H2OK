package com.h2ok.prannsss.app.live;

/** Remembers whether the live service would be running, and how often it was started and stopped. */
public final class FakeLiveServiceLauncher implements LiveServiceLauncher {

    private boolean running;
    private boolean refuseStarts;
    private int startCalls;
    private int stopCalls;

    /** Makes every start fail, like the system refusing a start from the background. */
    public void setRefuseStarts(boolean refuse) {
        this.refuseStarts = refuse;
    }

    public boolean isRunning() {
        return running;
    }

    public int getStartCalls() {
        return startCalls;
    }

    public int getStopCalls() {
        return stopCalls;
    }

    @Override
    public boolean start() {
        startCalls++;
        if (refuseStarts) {
            return false;
        }
        running = true;
        return true;
    }

    @Override
    public void stop() {
        stopCalls++;
        running = false;
    }
}
