package net.nasirloo.startup

/**
 * A custom exception for errors that occur during the startup process,
 * such as the detection of a circular dependency.
 */
class StartupException(message: String) : RuntimeException(message)

