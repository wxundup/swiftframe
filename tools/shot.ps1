# Saves what Windows shows for the benchmark's own window (never the desktop): tools/shot.ps1 <out.png> <seconds to wait>
param([string]$Out, [int]$Wait = 0)
Start-Sleep $Wait
Add-Type -AssemblyName System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class W {
 [StructLayout(LayoutKind.Sequential)] public struct R { public int L,T,Ri,B; }
 [StructLayout(LayoutKind.Sequential)] public struct P { public int X,Y; }
 [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint f);
 [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out R r);
 [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
 [DllImport("user32.dll")] public static extern IntPtr WindowFromPoint(P p);
}
"@
[void][W]::SetProcessDPIAware()
$p = Get-Process java | Where-Object { $_.MainWindowTitle -like 'Minecraft*26.1.1*' } | Select-Object -First 1
if (-not $p) { 'no game window'; exit 1 }
$r = New-Object W+R; [void][W]::GetWindowRect($p.MainWindowHandle, [ref]$r)
$w = $r.Ri - $r.L; $h = $r.B - $r.T
$seen = 0
foreach ($fx in 1,3,5,7,9) { foreach ($fy in 1,3,5,7,9) {
  $q = New-Object W+P; $q.X = $r.L + $w * $fx / 10; $q.Y = $r.T + $h * $fy / 10
  if ([W]::WindowFromPoint($q) -eq $p.MainWindowHandle) { $seen++ } } }
"window ${w}x${h} at $($r.L),$($r.T), in front and taking the mouse at $seen of 25 points"
$b = New-Object Drawing.Bitmap $w, $h; $g = [Drawing.Graphics]::FromImage($b); $dc = $g.GetHdc()
[void][W]::PrintWindow($p.MainWindowHandle, $dc, 2); $g.ReleaseHdc($dc); $b.Save($Out)
