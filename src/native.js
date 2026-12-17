import { Capacitor, registerPlugin } from "@capacitor/core";
import { App as CapacitorApp } from "@capacitor/app";
import { CapacitorCalendar } from "@ebarooni/capacitor-calendar";

/**
 * Every native bridge the app talks to, in one place.
 *
 * Kept separate so the modules that call a plugin never import a UI module just
 * to reach it.
 */

export const FinanceExport = registerPlugin("FinanceExport");
export const DailyNotifications = registerPlugin("DailyNotifications");
export const AutoCapture = registerPlugin("AutoCapture");

export const isNativePlatform = () => Capacitor.isNativePlatform();

export { Capacitor, CapacitorApp, CapacitorCalendar };
