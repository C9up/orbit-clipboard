/**
 * `@c9up/orbit-clipboard` on a phone: the app's OrbitClipboard module
 * (android/…/OrbitClipboardModule.kt), which `ream android:*` registers in
 * orbit's native module registry. The phone's bundler takes this file in
 * place of index.ts (the `react-native` condition and field); it exports what
 * index.ts exports.
 */
import type { Exception } from "@c9up/flare";
import { hasNativeModule, nativeModule } from "@c9up/orbit/modules";
// Not `export * as errors from`: React Native's Babel preset (what Metro runs
// over node_modules) does not transform an export namespace, and the bundle fails.
import * as errors from "./errors.js";
import {
	E_ORBIT_CLIPBOARD_DENIED,
	E_ORBIT_CLIPBOARD_TOO_LARGE,
	E_ORBIT_CLIPBOARD_UNAVAILABLE,
} from "./errors.js";
import { codeOf, messageOf } from "./platform.js";

interface NativeClipboard {
	writeText(text: string): Promise<void>;
	readText(): Promise<string>;
}

const NAME = "OrbitClipboard";

function native(): NativeClipboard {
	let present = false;
	try {
		present = hasNativeModule(NAME);
	} catch {
		// No registry at all: the same answer as no module.
	}
	if (!present) {
		throw new E_ORBIT_CLIPBOARD_UNAVAILABLE([
			"the OrbitClipboard module is not in the app: build it with `ream android:*`, which registers it",
		]);
	}
	return nativeModule<NativeClipboard>(NAME);
}

/** The module's codes; any other failure is an unavailable clipboard. */
const REFUSALS = new Map([
	["E_ORBIT_CLIPBOARD_DENIED", E_ORBIT_CLIPBOARD_DENIED],
	["E_ORBIT_CLIPBOARD_TOO_LARGE", E_ORBIT_CLIPBOARD_TOO_LARGE],
]);

function refused(error: unknown): Exception {
	const code = codeOf(error);
	const Refusal =
		(code === undefined ? undefined : REFUSALS.get(code)) ??
		E_ORBIT_CLIPBOARD_UNAVAILABLE;
	return new Refusal([messageOf(error)], { cause: error });
}

/** Put `text` on the system clipboard. */
export async function writeText(text: string): Promise<void> {
	const clipboard = native();
	try {
		await clipboard.writeText(text);
	} catch (error) {
		throw refused(error);
	}
}

/** The text on the system clipboard (`""` when it holds none). */
export async function readText(): Promise<string> {
	const clipboard = native();
	try {
		return await clipboard.readText();
	} catch (error) {
		throw refused(error);
	}
}

export { errors };
