# Consumer ProGuard Rules for HonorFlashOptimizer

# Keep public API for LSPosed module
-keep public class com.honor.flashoptimizer.HonorFlashOptimizerModule

# Keep engine for external use
-keep public class com.honor.flashoptimizer.FlashOptimizerEngine {
    public *;
}
-keep public class com.honor.flashoptimizer.OptimizationResult
-keep public class com.honor.flashoptimizer.OptimizationStatus