import { p256 as p256Curve } from '@noble/curves/p256'
import { gcm as gcmCipher } from '@noble/ciphers/aes'
import { hkdf as hkdfFn } from '@noble/hashes/hkdf'
import { sha256 as sha256Fn } from '@noble/hashes/sha256'

export declare const p256: typeof p256Curve
export declare const gcm: typeof gcmCipher
export declare const hkdf: typeof hkdfFn
export declare const sha256: typeof sha256Fn
