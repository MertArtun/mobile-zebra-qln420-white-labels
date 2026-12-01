// Build-time replacement for the desktop HTTP printer service only.
// All warehouse screens, styles, routing, roles and API clients remain original.
export type PrinterErrorCode = 'NOT_CONFIGURED' | 'NETWORK' | 'TIMEOUT' | 'SERVER' | 'CORS' | 'UNKNOWN';
export class PrinterError extends Error {
  readonly code: PrinterErrorCode;
  readonly status?: number;
  readonly cause?: unknown;
  constructor(code: PrinterErrorCode, message: string, options?: { status?: number; cause?: unknown }) {
    super(message); this.name = 'PrinterError'; this.code = code;
    this.status = options?.status; this.cause = options?.cause;
  }
}
export interface PrintTextParams { text: string; copies?: number; printer_name?: string }
export interface PrintTextResponse { success?: boolean; [key: string]: unknown }
export interface PrintFileParams { file: Blob | File; copies?: number; printer_name?: string }
type NativeChannel = { postMessage: (message: string) => void; onmessage: ((event: MessageEvent) => void) | null };
declare global { interface Window { FmnaBluetooth?: NativeChannel } }
const pending = new Map<string, { resolve: (value: any) => void; reject: (error: Error) => void; timer: ReturnType<typeof setTimeout> }>();
let serial = 0;
let installed: NativeChannel | undefined;
function request(method: string, payload: Record<string, unknown> = {}): Promise<any> {
  const channel = window.FmnaBluetooth;
  if (!channel) return Promise.reject(new PrinterError('NOT_CONFIGURED', 'Android Bluetooth bağlantısı bulunamadı.'));
  if (installed !== channel) {
    channel.onmessage = event => {
      let response;
      try { response = JSON.parse(event.data); } catch { return; }
      const task = pending.get(response.id);
      if (!task) return;
      pending.delete(response.id); clearTimeout(task.timer);
      if (response.ok) task.resolve(response.data);
      else task.reject(new PrinterError('SERVER', response.error || 'Bluetooth işlemi başarısız.'));
    };
    installed = channel;
  }
  return new Promise((resolve, reject) => {
    const id = `${Date.now()}-${++serial}`;
    const timer = setTimeout(() => {
      pending.delete(id);
      reject(new PrinterError('TIMEOUT', 'Yanıt alınamadı. Yeniden göndermeden önce yazıcıyı kontrol edin.'));
    }, 120_000);
    pending.set(id, { resolve, reject, timer });
    try { channel.postMessage(JSON.stringify({ id, method, ...payload })); }
    catch (error) { clearTimeout(timer); pending.delete(id); reject(mapAxiosError(error)); }
  });
}
export const setPrinterCountryIdFromGetByEmail = (_countryId: number | null | undefined) => {};
export const resolvePrinterBaseUrl = () => 'android-bluetooth';
export const mapAxiosError = (error: unknown): PrinterError => error instanceof PrinterError ? error
  : new PrinterError('UNKNOWN', error instanceof Error ? error.message : 'Bluetooth hatası', { cause: error });
export const getPrinters = async (): Promise<string[]> => (await request('printers')).printers;
export const printText = async (params: PrintTextParams): Promise<PrintTextResponse> => request('printText', { ...params, copies: params.copies ?? 1 });
export const printFile = async ({ file, copies = 1, printer_name }: PrintFileParams): Promise<PrintTextResponse> => {
  if (file.size > 8 * 1024 * 1024) throw new PrinterError('SERVER', 'Etiket dosyası en fazla 8 MB olabilir.');
  const base64 = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).split(',')[1]);
    reader.onerror = () => reject(new PrinterError('UNKNOWN', 'Etiket dosyası okunamadı.'));
    reader.readAsDataURL(file);
  });
  return request('printFile', { base64, mime: file.type, copies, printer_name });
};
export const usePrinterService = () => ({ getPrinters, printText, printFile });
