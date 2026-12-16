/**
 * One call in the browser and on a phone: the browser's navigator.clipboard,
 * and the app's OrbitClipboard module through orbit's native module registry.
 */
import { installFakeModules } from "@c9up/orbit/modules/testing";
import { afterEach, describe, expect, it, vi } from "vitest";

afterEach(() => {
	vi.unstubAllGlobals();
	Reflect.deleteProperty(globalThis, "__orbitNative");
	vi.resetModules();
});

/** A clipboard holding one text, refusing reads when `deny` names the error to throw. */
function fakeClipboard(deny?: { name?: string; code?: string }) {
	let held = "";
	const refuse = () => {
		const error = new Error("refused");
		if (deny?.name) error.name = deny.name;
		if (deny?.code) Object.assign(error, { code: deny.code });
		return error;
	};
	return {
		writeText: async (text: string) => {
			if (deny) throw refuse();
			held = text;
		},
		readText: async () => {
			if (deny) throw refuse();
			return held;
		},
	};
}

describe("in the browser", () => {
	it("writes and reads through navigator.clipboard", async () => {
		vi.stubGlobal("navigator", { clipboard: fakeClipboard() });
		const { readText, writeText } = await import("../../src/index.js");
		await writeText("1234 5678");
		expect(await readText()).toBe("1234 5678");
	});

	it("names a refusal and a missing clipboard", async () => {
		vi.stubGlobal("navigator", {
			clipboard: fakeClipboard({ name: "NotAllowedError" }),
		});
		const web = await import("../../src/index.js");
		const denied = await web.readText().catch((error: unknown) => error);
		expect(denied).toBeInstanceOf(web.errors.E_ORBIT_CLIPBOARD_DENIED);
		expect(denied).toMatchObject({ code: "E_ORBIT_CLIPBOARD_DENIED" });
		vi.stubGlobal("navigator", {});
		await expect(web.writeText("x")).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
		});
	});

	it("reads a refusal that is not an Error as an unavailable clipboard", async () => {
		const rejecting = (reason: unknown) => ({
			writeText: () => Promise.reject(reason),
			readText: () => Promise.reject(reason),
		});
		vi.stubGlobal("navigator", { clipboard: rejecting("blocked by policy") });
		const web = await import("../../src/index.js");
		await expect(web.readText()).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
			message: expect.stringContaining("blocked by policy"),
		});
		vi.stubGlobal("navigator", { clipboard: rejecting({ name: 42 }) });
		await expect(web.writeText("x")).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
		});
	});

	it("has no clipboard on the server", async () => {
		vi.stubGlobal("navigator", undefined);
		const { readText } = await import("../../src/index.js");
		await expect(readText()).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
		});
	});
});

describe("on a phone", () => {
	it("exports what the browser entry exports", async () => {
		const web = await import("../../src/index.js");
		const rn = await import("../../src/index.rn.js");
		expect(Object.keys(rn).sort()).toEqual(Object.keys(web).sort());
	});

	it("calls the app's OrbitClipboard module", async () => {
		const native = installFakeModules({ OrbitClipboard: fakeClipboard() });
		const { readText, writeText } = await import("../../src/index.rn.js");
		await writeText("safety 42 \u{1F600}");
		expect(await readText()).toBe("safety 42 \u{1F600}");
		expect(native.calls).toEqual([
			["OrbitClipboard", "writeText", ["safety 42 \u{1F600}"]],
			["OrbitClipboard", "readText", []],
		]);
	});

	it("names the module's refusal, and an app built without the module", async () => {
		installFakeModules({
			OrbitClipboard: fakeClipboard({ code: "E_ORBIT_CLIPBOARD_DENIED" }),
		});
		const rn = await import("../../src/index.rn.js");
		await expect(rn.readText()).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_DENIED",
		});
		await expect(rn.writeText("x")).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_DENIED",
		});
		vi.resetModules();
		installFakeModules({
			OrbitClipboard: fakeClipboard({ code: "E_ORBIT_CLIPBOARD_TOO_LARGE" }),
		});
		const huge = await import("../../src/index.rn.js");
		const tooLarge = await huge.readText().catch((error: unknown) => error);
		expect(tooLarge).toBeInstanceOf(huge.errors.E_ORBIT_CLIPBOARD_TOO_LARGE);
		expect(tooLarge).toMatchObject({ code: "E_ORBIT_CLIPBOARD_TOO_LARGE" });
		vi.resetModules();
		installFakeModules({});
		const bare = await import("../../src/index.rn.js");
		await expect(bare.writeText("x")).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
			message: expect.stringContaining("ream android:*"),
		});
		vi.resetModules();
		Reflect.deleteProperty(globalThis, "__orbitNative");
		const hostless = await import("../../src/index.rn.js");
		await expect(hostless.readText()).rejects.toMatchObject({
			code: "E_ORBIT_CLIPBOARD_UNAVAILABLE",
		});
	});
});
