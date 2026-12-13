// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Gitesh Raheja
package dev.gitesh.quietwake;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** QuietWake: battery rules, one class per scenario. Only System Framework (system_server) so far. */
public class Entry implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if ("android".equals(lp.packageName)) Widgets.hook(lp.classLoader);
    }
}
