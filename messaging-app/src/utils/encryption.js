// Client-side encryption utility for end-to-end encryption
// Note: In production, use Web Crypto API or a proper encryption library

class EncryptionService {
    constructor() {
        this.chatKeys = new Map();
    }

    async generateKey() {
        const key = await crypto.subtle.generateKey(
            {
                name: 'AES-GCM',
                length: 256,
            },
            true,
            ['encrypt', 'decrypt']
        );
        return key;
    }

    async importKey(base64Key) {
        const keyData = Uint8Array.from(atob(base64Key), c => c.charCodeAt(0));
        return await crypto.subtle.importKey(
            'raw',
            keyData,
            { name: 'AES-GCM', length: 256 },
            true,
            ['encrypt', 'decrypt']
        );
    }

    async encryptMessage(message, chatId) {
        try {
            let key = this.chatKeys.get(chatId);
            if (!key) {
                key = await this.generateKey();
                this.chatKeys.set(chatId, key);
            }

            const encoder = new TextEncoder();
            const data = encoder.encode(message);
            const iv = crypto.getRandomValues(new Uint8Array(12));

            const encrypted = await crypto.subtle.encrypt(
                { name: 'AES-GCM', iv: iv },
                key,
                data
            );

            const combined = new Uint8Array(iv.length + encrypted.byteLength);
            combined.set(iv);
            combined.set(new Uint8Array(encrypted), iv.length);

            return btoa(String.fromCharCode(...combined));
        } catch (error) {
            console.error('Encryption error:', error);
            return message; // Return plain text if encryption fails
        }
    }

    async decryptMessage(encryptedMessage, chatId) {
        try {
            const key = this.chatKeys.get(chatId);
            if (!key) {
                console.warn('No key found for chat, returning encrypted message');
                return encryptedMessage;
            }

            const combined = Uint8Array.from(atob(encryptedMessage), c => c.charCodeAt(0));
            const iv = combined.slice(0, 12);
            const data = combined.slice(12);

            const decrypted = await crypto.subtle.decrypt(
                { name: 'AES-GCM', iv: iv },
                key,
                data
            );

            const decoder = new TextDecoder();
            return decoder.decode(decrypted);
        } catch (error) {
            console.error('Decryption error:', error);
            return encryptedMessage; // Return as-is if decryption fails
        }
    }

    setChatKey(chatId, base64Key) {
        this.importKey(base64Key).then(key => {
            this.chatKeys.set(chatId, key);
        });
    }
}

export default new EncryptionService();
