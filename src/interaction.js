/**
 * Light haptic for confirmations, deletions and toggles. Already used app-wide.
 *
 * Silent where vibration is unavailable (desktop browsers), so callers never
 * have to guard it.
 */
export function haptic() {
  try { navigator.vibrate?.(12); } catch { /* unsupported */ }
}
