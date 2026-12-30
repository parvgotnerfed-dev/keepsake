package com.keepsake.journal.offline;

final class WidgetPage {
    static int capacity(int heightDp){return Math.max(1,Math.min(8,(heightDp-50)/40));}
    static int start(int total,int capacity,int offset,boolean next){
        int first=Math.max(0,offset)/capacity*capacity;
        if(next)first+=capacity;
        return first>=total?0:first;
    }
}
