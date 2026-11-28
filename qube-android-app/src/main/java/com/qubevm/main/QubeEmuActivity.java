package com.qubevm.main;

import android.os.Bundle;

import com.max2idea.android.qube.log.Logger;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;

public class QubeEmuActivity extends QubeActivity {

    @Override
    public void onCreate(Bundle bundle) {
        Config.clientClass = this.getClass();
        QubeApplication.applyArchQuirks();
        super.onCreate(bundle);
        Logger.setupLogFile("/qube/qube-log.txt");
    }

    @Override
    protected void loadQEMULib() {
        switch (QubeApplication.arch) {
            case x86_64:
                System.loadLibrary("qemu-system-x86_64");
                break;
            case aarch64:
                System.loadLibrary("qemu-system-aarch64");
                break;
            case ppc64:
                System.loadLibrary("qemu-system-ppc64");
                break;
            case sparc:
                System.loadLibrary("qemu-system-sparc");
                break;
            case m68k:
                System.loadLibrary("qemu-system-m68k");
                break;
            case hppa:
                System.loadLibrary("qemu-system-hppa");
                break;
            default:
                throw new IllegalStateException("Unsupported guest architecture: " + QubeApplication.arch);
        }
    }
}
