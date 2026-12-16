/**
 * 复制文本到剪贴板（兼容现代 Clipboard API 与非 HTTPS 环境降级）
 */
export async function copyText(text) {
    if (!text) return false

    // 1. 优先使用现代浏览器 Clipboard API
    if (navigator.clipboard && window.isSecureContext) {
        try {
            await navigator.clipboard.writeText(text)
            return true
        } catch {
            // 失败则走下方降级方案
        }
    }

    // 2. 降级方案：创建隐藏 textarea 选中并复制
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.position = 'fixed'
    textarea.style.left = '-9999px'
    textarea.style.top = '-9999px'
    document.body.appendChild(textarea)
    textarea.focus()
    textarea.select()

    let ok = false
    try {
        ok = document.execCommand('copy')
    } finally {
        document.body.removeChild(textarea)
    }
    return ok
}