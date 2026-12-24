package android.content.res
class AssetManager { fun open(n: String): java.io.InputStream = java.io.File("app/src/main/assets/$n").inputStream() }
