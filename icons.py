#!/usr/bin/env python3
"""Writes the line icons from the approved design as Android vector drawables."""
note='M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z'
cloud='M7 15a4.5 4.5 0 0 1 .4-9A6 6 0 0 1 19 8a3.6 3.6 0 0 1-.6 7z'
sun='M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M5 19l2-2M17 7l2-2'
line={
 'music':note,'cloud':cloud,'sun':sun,'moon':'M20 14a8.5 8.5 0 1 1-10-10 7 7 0 0 0 10 10z',
 'video':'M3 5h18v14H3zM10 9l5 3-5 3z','phone':'M6 3h4l1.5 5-2.5 2a12 12 0 0 0 5 5l2-2.5 5 1.5v4a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z',
 'pump':'M5 21V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16M3 21h14M8 7h4v4H8zM15 11h2a2 2 0 0 1 2 2v3a1.5 1.5 0 0 0 3 0V9l-3-3',
 'apps':'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z','close':'M5 5l14 14M19 5L5 19',
 'paper':'M6 3h9l4 4v14H6zM14 3v5h5M9 13h7M9 17h5','clock':'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2','park':'M4 4h16v16H4zM10 17V7h3a3 3 0 0 1 0 6h-3',
 'bluetooth':'M7 7l10 10-5 4V3l5 4L7 17','car':'M5 16v-4l2-5h10l2 5v4zM5 12h14M7 16v3M17 16v3M8 14h.01M16 14h.01',
 'web':'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18','files':'M3 6h6l2 3h10v11H3z',
 'pin':'M12 21s7-6.2 7-11.5A7 7 0 0 0 5 9.5C5 14.8 12 21 12 21zM12 7v5M9.5 9.5h5','store':'M5 3l14 9-14 9zM5 3l9 12.2M5 21l9-12.2',
 'radio':'M4 9h16v11H4zM6 9l11-5M8 16a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM13 13h4M13 16h4',
 'settings':'M4 7h9M17 7h3M4 17h3M11 17h9M15 9a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM9 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z',
 'eq':'M5 21v-7M5 10V3M12 21v-9M12 8V3M19 21v-5M19 12V3M2 14h6M9 8h6M16 16h6','terminal':'M3 5h18v14H3zM7 9l3 3-3 3M12 15h5',
 'fog':'M4 6h12M7 10h13M4 14h14M8 18h11','rain':cloud+'M9 18l-1 3M13 18l-1 3M17 18l-1 3','storm':cloud+'M13 14l-3 4h4l-3 4',
'snow':cloud+'M9 18v3M13 18v3M17 18v3M7.7 19.5h2.6M11.7 19.5h2.6M15.7 19.5h2.6','plus':'M12 5v14M5 12h14',
 'wind':'M3 9h11a3 3 0 1 0-3-3M3 13h15a3 3 0 1 1-3 3M3 17h7','hot':'M10 14V5a2 2 0 1 1 4 0v9a4 4 0 1 1-4 0zM12 9v8','offline':cloud+'M4 21L20 3',
 'tick':'M4.5 12.5l5 5 10-11','back':'M19 12H5M12 5l-7 7 7 7',
 'engine':'M7 9h2l2-2h5v3h2l1 2h2v6h-2l-1 1h-8l-3-3H5v-6zM2 10v5M2 12.5h3M13 7V4M10 4h6',
 'auto':'M10 17H3V5h18v4M14 12h6v9h-6zM16.5 18.5h1',
}
solid={'maps':'M12 2l8 19-8-4.4L4 21z','prev':'M20 4v16L8 12zM4 4h3v16H4z','next':'M4 4v16l12-8zM17 4h3v16h-3z','play':'M6 3l15 9-15 9z','pause':'M6 4h4v16H6zM14 4h4v16h-4z'}
speaker='M3 9v6h4l5 5V4L7 9z'
W='#FFFFFFFF'
def stroke(d): return f'<path android:strokeColor="{W}" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>'
def fill(d): return f'<path android:fillColor="{W}" android:pathData="{d}"/>'
out={k:stroke(v) for k,v in line.items()}|{k:fill(v) for k,v in solid.items()}
out['sound']=fill(speaker)+stroke('M16 8.5a5 5 0 0 1 0 7M19 6a9 9 0 0 1 0 12'); out['muted']=fill(speaker)+stroke('M16 9l6 6M22 9l-6 6')
import re
out={k:re.sub(r'(?<![\d.])\.(?=\d)','0.',v) for k,v in out.items()} # Some old displays crash on ".4".
for k,v in out.items():
    open(f'res/drawable/ic_{k}.xml','w').write(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="48dp" android:height="48dp" android:viewportWidth="24" android:viewportHeight="24">{v}</vector>\n')
print(len(out),'icons')
