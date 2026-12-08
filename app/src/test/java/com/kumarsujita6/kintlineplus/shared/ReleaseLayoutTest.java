// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.shared;

import java.util.Properties;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReleaseLayoutTest {
    @Test public void maskAndTimerSurviveProfileRoundTrip(){
        Layout l=new Layout(); l.rollback=56;
        Layout.Defect d=new Layout.Defect(0,477,479,1440);
        d.maskPadding=3;d.maskOffset=-1;d.maskColor=0xff883322;d.maskOn=false;l.defects.add(d);
        Properties p=new Properties();l.store(p); Layout restored=new Layout();restored.read(p);
        assertEquals(l.signature(),restored.signature());assertEquals(56,restored.rollback);
        assertEquals(473,d.maskStart(1440));assertEquals(482,d.maskEnd(1440));
        Layout.Box area=restored.resolve(1440,3088);assertEquals(960,area.width());assertEquals(2059,area.height());
    }
    @Test public void existingConfigGetsSafeDefaults(){
        Properties p=new Properties();p.setProperty("defects","1");p.setProperty("defect.0","0,0,0,1440");
        Layout l=new Layout();l.read(p);assertEquals(20,l.rollback);assertTrue(l.defects.get(0).maskOn);
        assertEquals(0xff000000,l.defects.get(0).maskColor);
    }
    @Test public void rejectInvalidTimerAndMask(){
        for(String entry:new String[]{"rollback=1","mask.0=true,-999,0,ff000000","mask.0=true,0,0,script"}){
            Properties p=new Properties();p.setProperty("defects","1");p.setProperty("defect.0","0,1,1,1440");
            String[] kv=entry.split("=");p.setProperty(kv[0],kv[1]);
            try{new Layout().read(p);fail("Invalid entry accepted");}catch(IllegalArgumentException expected){}
        }
    }
}
