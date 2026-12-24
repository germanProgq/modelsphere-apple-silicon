#include <mach-o/dyld.h>
#include <limits.h>
#include <stdlib.h>
#include <stdio.h>
#include <unistd.h>
#include <libgen.h>
#include <string.h>
#include <dlfcn.h>
#include <pthread.h>
typedef int (*JliLaunch)(int, char **, int, const char **, int, const char **,
                        const char *, const char *, const char *, const char *,
                        unsigned char, unsigned char, unsigned char, int);

static int fail(const char *reason) {
    perror(reason);
    return EXIT_FAILURE;
}

static int runJava(int argc, char **argv) {
    void *module = dlopen("../runtime/lib/jli/libjli.dylib", RTLD_NOW | RTLD_GLOBAL);
    JliLaunch launch = module ? (JliLaunch)dlsym(module, "JLI_Launch") : NULL;
    if (!launch) {
        fprintf(stderr, "Cannot start Java: %s\n", dlerror());
        return EXIT_FAILURE;
    }
    return launch(argc, argv, 0, NULL, 0, NULL, "1.8.0_514", "1.8",
                "java", "java", 0, 1, 0, 0);
}

int main(int argc, char **argv) {
    if (!pthread_main_np()) return runJava(argc, argv);
    char path[PATH_MAX], canonical[PATH_MAX];
    uint32_t capacity = sizeof path;
    if (_NSGetExecutablePath(path, &capacity) || !realpath(path, canonical))
        return fail("Cannot locate ModelSphere");
    const char *const start[] = {
        "../runtime/bin/java", "-Xdock:name=ModelSphere",
        "-Xdock:icon=../ModelSphere.icns", "-Dfile.encoding=UTF-8",
        "-Dapple.eawt.quitStrategy=CLOSE_ALL_WINDOWS", "-Xss8m", "-Xmx2048m", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=16", "-cp", ("../Launcher.jar:" OMS_CP), "ModelSphereMac"
    };
    size_t count = sizeof start / sizeof *start;
    char **params = calloc(count + (size_t)argc + 1, sizeof(char *));
    if (!params) return fail("Cannot prepare arguments");
    for (size_t i=0;i<count;i++) params[i]=(char *)start[i];
    for (int i=1;i<argc;i++) {
        if (!strncmp(argv[i], "-psn_", 5)) continue;
        char *absolute=realpath(argv[i], NULL);
        if (!absolute) return fail("Cannot resolve document path");
        params[count++]=absolute;
    }
    if (chdir(dirname(canonical)) || chdir("../Resources/ModelSphere"))
        return fail("Cannot locate application resources");
    return runJava((int)count, params);
}
