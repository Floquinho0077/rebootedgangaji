package com.rebootedgangaji.en

import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

interface IPowerUserService : IInterface {
    fun destroy()
    fun runShellCommand(command: String?): String

    companion object {
        const val DESCRIPTOR = "com.rebootedgangaji.en.IPowerUserService"
        const val TRANSACTION_DESTROY = IBinder.FIRST_CALL_TRANSACTION + 0
        const val TRANSACTION_RUN_SHELL = IBinder.FIRST_CALL_TRANSACTION + 1

        fun asInterface(obj: IBinder?): IPowerUserService? {
            if (obj == null) return null
            val iin = obj.queryLocalInterface(DESCRIPTOR)
            if (iin != null && iin is IPowerUserService) {
                return iin
            }
            return Proxy(obj)
        }
    }

    abstract class Stub : Binder(), IPowerUserService {
        init {
            attachInterface(this, DESCRIPTOR)
        }

        override fun asBinder(): IBinder = this

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            return when (code) {
                INTERFACE_TRANSACTION -> {
                    reply?.writeString(DESCRIPTOR)
                    true
                }
                TRANSACTION_DESTROY -> {
                    data.enforceInterface(DESCRIPTOR)
                    destroy()
                    reply?.writeNoException()
                    true
                }
                TRANSACTION_RUN_SHELL -> {
                    data.enforceInterface(DESCRIPTOR)
                    val cmd = data.readString()
                    val result = runShellCommand(cmd)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    true
                }
                else -> super.onTransact(code, data, reply, flags)
            }
        }
    }

    private class Proxy(private val remote: IBinder) : IPowerUserService {
        override fun asBinder(): IBinder = remote

        override fun destroy() {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                remote.transact(TRANSACTION_DESTROY, data, reply, 0)
                reply.readException()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        override fun runShellCommand(command: String?): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(DESCRIPTOR)
                data.writeString(command)
                remote.transact(TRANSACTION_RUN_SHELL, data, reply, 0)
                reply.readException()
                reply.readString().orEmpty()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }
    }
}

@Keep
class PowerUserService : IPowerUserService.Stub() {

    override fun runShellCommand(command: String?): String {
        val cmd = command?.trim().orEmpty()
        if (cmd.isEmpty()) return "Empty command."

        return try {
            val process = ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start()

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readText().trim()
            }
            val exitCode = process.waitFor()

            when {
                exitCode == 0 && output.isNotEmpty() -> "Shizuku executed: $output"
                exitCode == 0 -> "Command dispatched via Shizuku."
                output.isNotEmpty() -> "Shizuku exited ($exitCode): $output"
                else -> "Shizuku exited with code $exitCode."
            }
        } catch (e: Exception) {
            "Shizuku execution failed: ${e.message ?: "unknown error"}"
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}