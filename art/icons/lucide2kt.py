import re, sys, os, xml.etree.ElementTree as ET
SRC = "/home/claude/ext/lucide/icons"
OUT = sys.argv[1]
# Material name -> (lucide file, filled-variant mode)  mode: "fill" = isi bentuk, "bold" = garis lebih tebal
MAP = {
 "AccountCircle":"circle-user-round","Add":"plus","ArrowBack":"arrow-left","ArrowDropDown":"chevron-down",
 "AutoAwesome":"sparkles","BlurOn":"blend","Bolt":"zap","Bookmark":"bookmark","BookmarkBorder":"bookmark",
 "CardGiftcard":"gift","ChatBubbleOutline":"message-circle","Check":"check","CheckCircle":"circle-check",
 "Close":"x","CloudDownload":"cloud-download","Code":"code-xml","Collections":"images","ContentCopy":"copy",
 "DeleteOutline":"trash","Download":"download","Email":"mail","ExpandLess":"chevron-up","ExpandMore":"chevron-down",
 "Favorite":"heart","Forum":"messages-square","Info":"info","LocalFireDepartment":"flame","LocalOffer":"tag",
 "LocationOn":"map-pin","Logout":"log-out","Memory":"cpu","Notifications":"bell","OpenInNew":"external-link",
 "Person":"user-round","PictureAsPdf":"file-text","PlayArrow":"play","Public":"globe","Refresh":"refresh-cw",
 "Repeat":"repeat-2","Schedule":"clock","Search":"search","Send":"send-horizontal","Settings":"settings",
 "SettingsEthernet":"network","Share":"share-2","Storefront":"store","SwapHoriz":"arrow-left-right",
 "SwapVert":"arrow-up-down","Translate":"languages","Verified":"badge-check","Videocam":"video",
 "VisibilityOff":"eye-off","VpnKey":"key-round","MoreHoriz":"ellipsis","Pause":"pause","SkipNext":"skip-forward","SkipPrevious":"skip-back","Shuffle":"shuffle","RepeatAll":"repeat","RepeatOne":"repeat-1","MusicNote":"headphones",
 "ShieldCheck":"shield-check","ShieldAlert":"shield-alert","Hourglass":"hourglass",
}
TRUE_FILL = {"Bookmark","Favorite","LocalFireDepartment","PlayArrow","AutoAwesome","Pause","SkipNext","SkipPrevious"}
f = lambda v: float(v)
def n(x): 
    s = ("%.3f" % x).rstrip("0").rstrip(".")
    return s if s != "-0" else "0"
def el2d(e):
    t = e.tag.split("}")[-1]; a = e.attrib
    if t == "path": return a["d"]
    if t == "line": return f"M{n(f(a['x1']))} {n(f(a['y1']))}L{n(f(a['x2']))} {n(f(a['y2']))}"
    if t in ("polyline","polygon"):
        pts = re.findall(r"-?[\d.]+", a["points"]); pr = list(zip(pts[::2], pts[1::2]))
        d = "M" + " L".join(f"{x} {y}" for x, y in pr)
        return d + ("Z" if t == "polygon" else "")
    if t in ("circle","ellipse"):
        cx, cy = f(a["cx"]), f(a["cy"]); rx = f(a.get("r", a.get("rx"))); ry = f(a.get("r", a.get("ry")))
        return f"M{n(cx-rx)} {n(cy)}a{n(rx)} {n(ry)} 0 1 0 {n(2*rx)} 0a{n(rx)} {n(ry)} 0 1 0 {n(-2*rx)} 0Z"
    if t == "rect":
        x, y, w, h = f(a.get("x",0)), f(a.get("y",0)), f(a["width"]), f(a["height"]); r = f(a.get("rx", a.get("ry", 0)))
        if r <= 0: return f"M{n(x)} {n(y)}h{n(w)}v{n(h)}h{n(-w)}Z"
        r = min(r, w/2, h/2)
        return (f"M{n(x+r)} {n(y)}h{n(w-2*r)}a{n(r)} {n(r)} 0 0 1 {n(r)} {n(r)}v{n(h-2*r)}a{n(r)} {n(r)} 0 0 1 {n(-r)} {n(r)}"
                f"h{n(-(w-2*r))}a{n(r)} {n(r)} 0 0 1 {n(-r)} {n(-r)}v{n(-(h-2*r))}a{n(r)} {n(r)} 0 0 1 {n(r)} {n(-r)}Z")
    raise SystemExit("unknown " + t)
def paths(name):
    root = ET.parse(os.path.join(SRC, name + ".svg")).getroot()
    return [el2d(e) for e in root if e.tag.split("}")[-1] != "title"]
out = ["package id.hpdealfinder.ui.icons","",
"import androidx.compose.ui.graphics.Color","import androidx.compose.ui.graphics.SolidColor",
"import androidx.compose.ui.graphics.StrokeCap","import androidx.compose.ui.graphics.StrokeJoin",
"import androidx.compose.ui.graphics.vector.ImageVector","import androidx.compose.ui.graphics.vector.addPathNodes",
"import androidx.compose.ui.unit.dp","",
"/**"," * Set ikon MallHunt: satu gaya garis (Lucide, ISC License, lucide.dev) supaya semua ikon seragam."," * Dibuat oleh art/icons/lucide2kt.py. Varian *Filled: diisi penuh atau garis lebih tebal untuk status aktif."," */",
"object MhIcons {",
"    private const val STROKE = 1.75f","    private const val STROKE_BOLD = 2.4f","",
"    private fun icon(name: String, filled: Boolean, width: Float, vararg d: String): ImageVector {",
"        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)",
"        for (p in d) {",
"            b.addPath(",
"                pathData = addPathNodes(p),",
"                fill = if (filled) SolidColor(Color.Black) else null,",
"                stroke = SolidColor(Color.Black),",
"                strokeLineWidth = width,",
"                strokeLineCap = StrokeCap.Round,",
"                strokeLineJoin = StrokeJoin.Round",
"            )","        }","        return b.build()","    }",""]
for mat, luc in sorted(MAP.items()):
    ds = ", ".join('"%s"' % d for d in paths(luc))
    out.append(f'    val {mat}: ImageVector by lazy {{ icon("{mat}", false, STROKE, {ds}) }}')
    if mat in TRUE_FILL:
        out.append(f'    val {mat}Filled: ImageVector by lazy {{ icon("{mat}Filled", true, STROKE, {ds}) }}')
    else:
        out.append(f'    val {mat}Filled: ImageVector by lazy {{ icon("{mat}Filled", false, STROKE_BOLD, {ds}) }}')
out.append("}")
open(OUT, "w").write("\n".join(out) + "\n")
print(len(MAP), "ikon")
