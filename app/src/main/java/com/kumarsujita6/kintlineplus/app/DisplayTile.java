// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.service.quicksettings.*;
import android.content.*;
import com.kumarsujita6.kintlineplus.shared.*;
public final class DisplayTile extends TileService {
    static void changed(Context c) {requestListeningState(c,new ComponentName(c,DisplayTile.class));}
    static int state(boolean online, boolean ready, boolean shifted) {
        return !online || !ready ? Tile.STATE_UNAVAILABLE : shifted ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
    }
    @Override public void onStartListening(){super.onStartListening();refresh();}
    private void refresh(){
        Tile t=getQsTile();if(t==null)return;
        EngineLink.Geometry g=PanelService.lastGeometry;
        Conf c=Settings.conf(this);boolean online=PanelService.engineConnected, shifted=g!=null && g.shiftOn;
        t.setState(state(online,c.isConfigured(),shifted));
        t.setLabel("Reduced display");t.setSubtitle(!online?"Activate engine":!c.isConfigured()?"Calibrate first":shifted?"Reduced":c.enabled?"Temporarily full":"Full display");
        t.updateTile();
    }
    @Override public void onClick(){super.onClick();Conf c=Settings.conf(this);if(PanelService.engineConnected && c.isConfigured()){
        c.enabled=!c.enabled;Settings.save(this,c);PanelService.command(Proto.RELOAD);
    }refresh();}
}
