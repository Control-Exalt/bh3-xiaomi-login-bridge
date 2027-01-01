#ifndef SEND_FLAGS
#ifdef MSG_NOSIGNAL
#define SEND_FLAGS MSG_NOSIGNAL
#else
#define SEND_FLAGS 0
#endif
#endif
/*
 * Cross-platform JNI socket bridge for com.mi.milink.sdk.connection.ConnectionImpl.
 * Protocol / protobuf / MiLink framing stay in official Java mio_sdk; only raw TCP lives here.
 * Linux output: libmilinkconnection.so & libconnectionbase.so
 * Windows output: milinkconnection.dll & connectionbase.dll
 */
#ifdef _WIN32
  #ifndef WIN32_LEAN_AND_MEAN
    #define WIN32_LEAN_AND_MEAN
  #endif
  #include <winsock2.h>
  #include <ws2tcpip.h>
  #include <windows.h>
  #define sock_close_raw(s) closesocket(s)
  typedef int sock_optlen_t;
#else
  #define _GNU_SOURCE
  #include <pthread.h>
  #include <unistd.h>
  #include <fcntl.h>
  #include <netdb.h>
  #include <sys/types.h>
  #include <sys/socket.h>
  #include <sys/time.h>
  #include <sys/poll.h>
  #include <netinet/tcp.h>
  #include <errno.h>
  #define sock_close_raw(s) close(s)
  typedef socklen_t sock_optlen_t;
#endif

#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#ifdef _WIN32
typedef SOCKET sock_t;
#define SOCK_INV INVALID_SOCKET
#define SOCK_ERR_LAST (int)WSAGetLastError()
typedef CRITICAL_SECTION mi_mutex_t;
typedef CONDITION_VARIABLE mi_cond_t;
static void mi_mutex_init(mi_mutex_t *m) { InitializeCriticalSection(m); }
static void mi_mutex_lock(mi_mutex_t *m) { EnterCriticalSection(m); }
static void mi_mutex_unlock(mi_mutex_t *m) { LeaveCriticalSection(m); }
static void mi_cond_init(mi_cond_t *c) { InitializeConditionVariable(c); }
static void mi_cond_signal(mi_cond_t *c) { WakeConditionVariable(c); }
static void mi_cond_wait(mi_cond_t *c, mi_mutex_t *m) { SleepConditionVariableCS(c, m, INFINITE); }
static void mi_cond_timedwait_ms(mi_cond_t *c, mi_mutex_t *m, long long ms) {
    if (ms < 1) ms = 1;
    if (ms > 86400000LL) ms = 86400000LL;
    SleepConditionVariableCS(c, m, (DWORD)ms);
}
typedef void *(*mi_fn_t)(void *);
typedef struct { mi_fn_t fn; void *arg; } mi_thr_pack;
static DWORD WINAPI mi_thr_entry(LPVOID p) {
    mi_thr_pack *pk = (mi_thr_pack *)p;
    mi_fn_t fn = pk->fn;
    void *arg = pk->arg;
    free(pk);
    fn(arg);
    return 0;
}
static int mi_spawn_detached(mi_fn_t fn, void *arg) {
    mi_thr_pack *pk = (mi_thr_pack *)malloc(sizeof(mi_thr_pack));
    if (!pk) return 0;
    pk->fn = fn; pk->arg = arg;
    HANDLE h = CreateThread(NULL, 0, mi_thr_entry, pk, 0, NULL);
    if (!h) { free(pk); return 0; }
    CloseHandle(h);
    return 1;
}
#else
typedef int sock_t;
#define SOCK_INV (-1)
#define SOCK_ERR_LAST errno
typedef pthread_mutex_t mi_mutex_t;
typedef pthread_cond_t mi_cond_t;
static void mi_mutex_init(mi_mutex_t *m) { pthread_mutex_init(m, NULL); }
static void mi_mutex_lock(mi_mutex_t *m) { pthread_mutex_lock(m); }
static void mi_mutex_unlock(mi_mutex_t *m) { pthread_mutex_unlock(m); }
static void mi_cond_init(mi_cond_t *c) { pthread_cond_init(c, NULL); }
static void mi_cond_signal(mi_cond_t *c) { pthread_cond_signal(c); }
static void mi_cond_wait(mi_cond_t *c, mi_mutex_t *m) { pthread_cond_wait(c, m); }
static void mi_cond_timedwait_ms(mi_cond_t *c, mi_mutex_t *m, long long ms) {
    struct timespec ts;
    if (ms < 1) ms = 1;
    clock_gettime(CLOCK_REALTIME, &ts);
    ts.tv_sec += (time_t)(ms / 1000);
    ts.tv_nsec += (long)((ms % 1000) * 1000000L);
    while (ts.tv_nsec >= 1000000000L) { ts.tv_sec++; ts.tv_nsec -= 1000000000L; }
    pthread_cond_timedwait(c, m, &ts);
}
typedef void *(*mi_fn_t)(void *);
static int mi_spawn_detached(mi_fn_t fn, void *arg) {
    pthread_t t;
    if (pthread_create(&t, NULL, fn, arg) == 0) { pthread_detach(t); return 1; }
    return 0;
}
#endif

static void close_sock_pair(sock_t s) {
    if (s == SOCK_INV) return;
#ifdef _WIN32
    shutdown(s, SD_BOTH);
    closesocket(s);
#else
    shutdown(s, SHUT_RDWR);
    close(s);
#endif
}

static long long now_ms(void) {
#ifdef _WIN32
    return (long long)GetTickCount64();
#else
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long)ts.tv_sec * 1000LL + ts.tv_nsec / 1000000LL;
#endif
}

static int sock_err_recoverable(void) {
#ifdef _WIN32
    int e = WSAGetLastError();
    return e == WSAEINTR || e == WSAEWOULDBLOCK || e == WSAETIMEDOUT;
#else
    return errno == EINTR || errno == EAGAIN || errno == EWOULDBLOCK;
#endif
}
static int sock_err_is_intr(int e) {
#ifdef _WIN32
    return e == WSAEINTR;
#else
    return e == EINTR;
#endif
}
static int sock_err_in_progress(int e) {
#ifdef _WIN32
    return e == WSAEWOULDBLOCK || e == WSAEINPROGRESS || e == WSAEALREADY;
#else
    return e == EINPROGRESS || e == EWOULDBLOCK;
#endif
}
static int sock_timeout_code(void) {
#ifdef _WIN32
    return WSAETIMEDOUT;
#else
    return ETIMEDOUT;
#endif
}
static void sock_set_nonblock(sock_t s, int nb) {
#ifdef _WIN32
    u_long m = nb ? 1UL : 0UL;
    ioctlsocket(s, FIONBIO, &m);
#else
    int fl = fcntl(s, F_GETFL, 0);
    if (nb) fcntl(s, F_SETFL, fl | O_NONBLOCK);
    else fcntl(s, F_SETFL, fl & ~O_NONBLOCK);
#endif
}
static int sock_wait_writable(sock_t s, int timeout_ms) {
#ifdef _WIN32
    fd_set wf, ef;
    FD_ZERO(&wf); FD_SET(s, &wf);
    FD_ZERO(&ef); FD_SET(s, &ef);
    struct timeval tv;
    tv.tv_sec = timeout_ms / 1000;
    tv.tv_usec = (long)(timeout_ms % 1000) * 1000;
    int rc = select(0, NULL, &wf, &ef, &tv);
    if (rc <= 0) return -1;
    return (FD_ISSET(s, &wf) || FD_ISSET(s, &ef)) ? 0 : -1;
#else
    struct pollfd pfd;
    pfd.fd = s; pfd.events = POLLOUT | POLLWRBAND; pfd.revents = 0;
    int pr = poll(&pfd, 1, timeout_ms);
    if (pr > 0 && (pfd.revents & (POLLOUT | POLLERR | POLLHUP))) return 0;
    return -1;
#endif
}

static JavaVM *g_jvm = NULL;
static jclass g_conn_cls = NULL;
static jmethodID g_post_event = NULL;
static jmethodID g_int_valueof = NULL;
static jfieldID g_native_ctx_field = NULL;

typedef struct Task {
    int msg_type;          /* postEventFromNative msgType */
    jint arg1;
    jint arg2;
    jobject obj_ref;       /* global ref or NULL */
    long long due_ms;      /* monotonic ms when to deliver */
    struct Task *next;
} Task;

typedef struct ConnCtx {
    jobject weak_ref;      /* global ref to WeakReference<ConnectionImpl> */
    int worker_tid;
    int worker_started;
    int stop_worker;
    int loop_running;
    mi_mutex_t q_lock;
    mi_cond_t q_cond;
    Task *head;

    mi_mutex_t fd_lock;
    mi_mutex_t send_lock;
    sock_t fd;
    int fd_gen;
} ConnCtx;



static JNIEnv *attach_env(void) {
    JNIEnv *env = NULL;
    if (!g_jvm) return NULL;
    if ((*g_jvm)->GetEnv(g_jvm, (void **)&env, JNI_VERSION_1_6) == JNI_OK) return env;
    if ((*g_jvm)->AttachCurrentThread(g_jvm, (void **)&env, NULL) == JNI_OK) return env;
    return NULL;
}

static void call_post_event(ConnCtx *ctx, int msg_type, jint a1, jint a2, jobject obj_local_or_global, int already_global) {
    JNIEnv *env = attach_env();
    if (!env) return;
    jobject obj_param = obj_local_or_global;
    if (obj_local_or_global && !already_global) {
        obj_param = (*env)->NewGlobalRef(env, obj_local_or_global);
    }
    (*env)->CallStaticVoidMethod(env, g_conn_cls, g_post_event, ctx->weak_ref, (jint)msg_type, a1, a2, obj_param);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionDescribe(env);
        (*env)->ExceptionClear(env);
    }
    if (obj_param && !obj_local_or_global) {
        (*env)->DeleteLocalRef(env, obj_param);
    }
    if (already_global && obj_local_or_global) {
        (*env)->DeleteGlobalRef(env, obj_local_or_global);
    }
}

static void enqueue_task(ConnCtx *ctx, int msg_type, jint a1, jint a2, jobject obj_global_taken, long long due_ms) {
    if (ctx->stop_worker) {
        if (obj_global_taken) {
            JNIEnv *env = attach_env();
            if (env) (*env)->DeleteGlobalRef(env, obj_global_taken);
        }
        return;
    }
    Task *t = (Task *)calloc(1, sizeof(Task));
    if (!t) return;
    t->msg_type = msg_type;
    t->arg1 = a1;
    t->arg2 = a2;
    t->obj_ref = obj_global_taken;
    t->due_ms = due_ms;
    t->next = NULL;

    mi_mutex_lock(&ctx->q_lock);
    Task **pp = &ctx->head;
    while (*pp && (*pp)->due_ms <= due_ms) pp = &(*pp)->next;
    t->next = *pp;
    *pp = t;
    mi_cond_signal(&ctx->q_cond);
    mi_mutex_unlock(&ctx->q_lock);
}

/* Called only when ctx->fd was swapped away from old_fd (returns 1 on winner). */
static int close_socket_once(ConnCtx *ctx, sock_t old_fd, int *out_is_current) {
    int won = 0;
    mi_mutex_lock(&ctx->fd_lock);
    if (ctx->fd == old_fd) {
        ctx->fd = SOCK_INV;
        ctx->fd_gen++;
        won = 1;
    }
    mi_mutex_unlock(&ctx->fd_lock);
    if (won) close_sock_pair(old_fd);
    if (out_is_current) *out_is_current = won;
    return won;
}

static void *recv_loop(void *arg);
static void *connect_worker(void *arg);

typedef struct ConnReqArgs {
    ConnCtx *ctx;
    char *host;
    int port;
    int timeout_ms;
    int proxy_port;
    char *proxy_ip;
    int gen_at_call;
} ConnReqArgs;

static void *worker_main(void *arg) {
    ConnCtx *ctx = (ConnCtx *)arg;
    attach_env();
    for (;;) {
        mi_mutex_lock(&ctx->q_lock);
        while (1) {
            long long now = now_ms();
            if (ctx->stop_worker) {
                Task *t = ctx->head;
                ctx->head = NULL;
                mi_mutex_unlock(&ctx->q_lock);
                JNIEnv *env = attach_env();
                while (t) {
                    Task *nx = t->next;
                    if (t->obj_ref && env) (*env)->DeleteGlobalRef(env, t->obj_ref);
                    free(t);
                    t = nx;
                }
                goto worker_exit;
            }
            if (ctx->head && ctx->head->due_ms <= now) {
                Task *t = ctx->head;
                ctx->head = t->next;
                mi_mutex_unlock(&ctx->q_lock);
                JNIEnv *env = attach_env();
                if (env) {
                    (*env)->CallStaticVoidMethod(env, g_conn_cls, g_post_event,
                        ctx->weak_ref, (jint)t->msg_type, t->arg1, t->arg2, t->obj_ref);
                    if ((*env)->ExceptionCheck(env)) {
                        (*env)->ExceptionDescribe(env);
                        (*env)->ExceptionClear(env);
                    }
                    if (t->obj_ref) (*env)->DeleteGlobalRef(env, t->obj_ref);
                }
                free(t);
                mi_mutex_lock(&ctx->q_lock);
                continue;
            }
            if (ctx->head) {
                long long wait_ms = ctx->head->due_ms - now;
                if (wait_ms < 1) wait_ms = 1;
                mi_cond_timedwait_ms(&ctx->q_cond, &ctx->q_lock, wait_ms);
            } else {
                mi_cond_wait(&ctx->q_cond, &ctx->q_lock);
            }
        }
    }
worker_exit:
    if (g_jvm) (*g_jvm)->DetachCurrentThread(g_jvm);
    return NULL;
}

/* ---------------- JNI exports ---------------- */

JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_native_1init(JNIEnv *env, jclass cls) {
    (*env)->GetJavaVM(env, &g_jvm);
    g_conn_cls = (jclass)(*env)->NewGlobalRef(env, cls);
    g_post_event = (*env)->GetStaticMethodID(env, cls, "postEventFromNative", "(Ljava/lang/Object;IIILjava/lang/Object;)V");
    jclass int_cls = (*env)->FindClass(env, "java/lang/Integer");
    g_int_valueof = (*env)->GetStaticMethodID(env, int_cls, "valueOf", "(I)Ljava/lang/Integer;");
    (*env)->DeleteLocalRef(env, int_cls);
    g_native_ctx_field = (*env)->GetFieldID(env, cls, "mNativeContext", "J");
    fprintf(stderr, "[mio-bridge] native_init ok post_event=%p\n", (void *)g_post_event);
}

JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_native_1setup(JNIEnv *env, jobject self, jobject weak_ref, jint mtype, jint flag) {
    ConnCtx *ctx = (ConnCtx *)calloc(1, sizeof(ConnCtx));
    if (!ctx) return;
    ctx->weak_ref = (*env)->NewGlobalRef(env, weak_ref);
    ctx->fd = SOCK_INV;
    ctx->fd_gen = 1;
    ctx->loop_running = 1;
    mi_mutex_init(&ctx->q_lock);
    mi_cond_init(&ctx->q_cond);
    mi_mutex_init(&ctx->fd_lock);
    mi_mutex_init(&ctx->send_lock);
    ctx->worker_started = mi_spawn_detached(worker_main, ctx);
    if (g_native_ctx_field) {
        (*env)->SetLongField(env, self, g_native_ctx_field, (jlong)(intptr_t)ctx);
    }
    fprintf(stderr, "[mio-bridge] native_setup ctx=%p type=%d flag=%d\n", (void *)ctx, (int)mtype, (int)flag);
    enqueue_task(ctx, 0, 0, 0, NULL, now_ms());
}

static ConnCtx *ctx_from_self(JNIEnv *env, jobject self) {
    if (!g_native_ctx_field) return NULL;
    return (ConnCtx *)(intptr_t)(*env)->GetLongField(env, self, g_native_ctx_field);
}

static void stop_ctx(ConnCtx *ctx, int notify_disc) {
    if (!ctx) return;
    mi_mutex_lock(&ctx->fd_lock);
    sock_t fd = ctx->fd;
    ctx->fd = SOCK_INV;
    ctx->fd_gen++;
    mi_mutex_unlock(&ctx->fd_lock);
    if (fd != SOCK_INV) close_sock_pair(fd);
    if (notify_disc && !ctx->stop_worker) {
        enqueue_task(ctx, 2, 0, 0, NULL, now_ms());
    }
    ctx->loop_running = 0;
}

JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_native_1finalize(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return;
    stop_ctx(ctx, 0);
    ctx->stop_worker = 1;
    mi_mutex_lock(&ctx->q_lock);
    mi_cond_signal(&ctx->q_cond);
    mi_mutex_unlock(&ctx->q_lock);
    if (g_native_ctx_field) (*env)->SetLongField(env, self, g_native_ctx_field, 0);
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_start(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return JNI_FALSE;
    ctx->loop_running = 1;
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_stop(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return JNI_FALSE;
    stop_ctx(ctx, 0);
    ctx->stop_worker = 1;
    mi_mutex_lock(&ctx->q_lock);
    mi_cond_signal(&ctx->q_cond);
    mi_mutex_unlock(&ctx->q_lock);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_wakeUp(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return;
    mi_mutex_lock(&ctx->q_lock);
    mi_cond_signal(&ctx->q_cond);
    mi_mutex_unlock(&ctx->q_lock);
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_postMessage(JNIEnv *env, jobject self, jint uMsg, jint refNo, jint wParam) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx || ctx->stop_worker) return JNI_FALSE;
    jclass icls = (*env)->FindClass(env, "java/lang/Integer");
    jobject iobj = icls ? (*env)->CallStaticObjectMethod(env, icls, g_int_valueof, refNo) : NULL;
    jobject gref = iobj ? (*env)->NewGlobalRef(env, iobj) : NULL;
    if (iobj) (*env)->DeleteLocalRef(env, iobj);
    if (icls) (*env)->DeleteLocalRef(env, icls);
    /* For uMsg=3 (read timeout check) don't spin: deliver normally via queue */
    enqueue_task(ctx, 8, uMsg, wParam, gref, now_ms());
    return JNI_TRUE;
}

typedef struct {
    ConnCtx *ctx;
    sock_t fd;
    int gen;
} RecvArgs;

static void *recv_loop(void *arg) {
    RecvArgs *ra = (RecvArgs *)arg;
    ConnCtx *ctx = ra->ctx;
    sock_t fd = ra->fd;
    int gen = ra->gen;
    free(ra);
    attach_env();
    char buf[32768];
    for (;;) {
        if (ctx->stop_worker) break;
        mi_mutex_lock(&ctx->fd_lock);
        int still = (ctx->fd == fd && ctx->fd_gen == gen);
        mi_mutex_unlock(&ctx->fd_lock);
        if (!still) break;

        int n = (int)recv(fd, buf, (int)sizeof(buf), 0);
        if (n > 0) {
            JNIEnv *env = attach_env();
            if (!env) break;
            jbyteArray arr = (*env)->NewByteArray(env, (jsize)n);
            if (!arr) break;
            (*env)->SetByteArrayRegion(env, arr, 0, (jsize)n, (const jbyte *)buf);
            jobject gref = (*env)->NewGlobalRef(env, arr);
            (*env)->DeleteLocalRef(env, arr);
            enqueue_task(ctx, 5, 0, 0, gref, now_ms());
        } else if (n == 0 || !sock_err_recoverable()) {
            if (close_socket_once(ctx, fd, NULL)) {
                enqueue_task(ctx, 2, 0, 0, NULL, now_ms());
            }
            break;
        }
    }
    return NULL;
}

static void *connect_worker(void *arg) {
    ConnReqArgs *ca = (ConnReqArgs *)arg;
    ConnCtx *ctx = ca->ctx;
    const char *target_host = (ca->proxy_ip && ca->proxy_ip[0]) ? ca->proxy_ip : ca->host;
    int target_port = (ca->proxy_ip && ca->proxy_ip[0] && ca->proxy_port > 0) ? ca->proxy_port : ca->port;
    char port_str[32];
    snprintf(port_str, sizeof(port_str), "%d", target_port);

    struct addrinfo hints, *res = NULL, *it = NULL;
    memset(&hints, 0, sizeof(hints));
    hints.ai_family = AF_UNSPEC;
    hints.ai_socktype = SOCK_STREAM;
    int gai = getaddrinfo(target_host, port_str, &hints, &res);
    int ok = 0, err_code = 1; sock_t connected_fd = SOCK_INV;

    if (gai == 0) {
        int timeout = ca->timeout_ms > 0 ? ca->timeout_ms : 10000;
        if (timeout > 15000) timeout = 15000;
        for (it = res; it; it = it->ai_next) {
            sock_t s = socket(it->ai_family, it->ai_socktype, it->ai_protocol);
            if (s == SOCK_INV) continue;
            sock_set_nonblock(s, 1);
            int rc = connect(s, it->ai_addr, (int)it->ai_addrlen);
            if (rc == 0) { ok = 1; connected_fd = s; break; }
            int serr = SOCK_ERR_LAST;
            if (sock_err_in_progress(serr)) {
                if (sock_wait_writable(s, timeout) == 0) {
                    int so_err = 0; sock_optlen_t sl = (sock_optlen_t)sizeof(so_err);
                    getsockopt(s, SOL_SOCKET, SO_ERROR, (char *)&so_err, &sl);
                    if (so_err == 0) { ok = 1; connected_fd = s; break; }
                    err_code = so_err ? so_err : 2;
                } else {
                    err_code = sock_timeout_code();
                }
            } else {
                err_code = serr ? serr : 2;
            }
            sock_close_raw(s);
        }
        freeaddrinfo(res);
    }

    if (ok && connected_fd != SOCK_INV) {
        sock_set_nonblock(connected_fd, 0);
        int one = 1;
        setsockopt(connected_fd, IPPROTO_TCP, TCP_NODELAY, (const char *)&one, sizeof(one));
#ifdef _WIN32
        DWORD tv_ms = 500; /* 500ms timeout so recv can poll ctx state */
        setsockopt(connected_fd, SOL_SOCKET, SO_RCVTIMEO, (const char *)&tv_ms, sizeof(tv_ms));
#else
        struct timeval tv;
        tv.tv_sec = 0; tv.tv_usec = 500000;
        setsockopt(connected_fd, SOL_SOCKET, SO_RCVTIMEO, (const char *)&tv, sizeof(tv));
#endif

        int gen;
        mi_mutex_lock(&ctx->fd_lock);
        sock_t old = ctx->fd;
        ctx->fd = connected_fd;
        ctx->fd_gen++;
        gen = ctx->fd_gen;
        mi_mutex_unlock(&ctx->fd_lock);
        if (old != SOCK_INV) close_sock_pair(old);

        fprintf(stderr, "[mio-bridge] TCP connected %s:%d fd=%lld\n", ca->host, ca->port, (long long)(intptr_t)connected_fd);
        enqueue_task(ctx, 1, 1, 0, NULL, now_ms());

        RecvArgs *ra = (RecvArgs *)calloc(1, sizeof(RecvArgs));
        ra->ctx = ctx; ra->fd = connected_fd; ra->gen = gen;
        if (!mi_spawn_detached(recv_loop, ra)) free(ra);
    } else {
        fprintf(stderr, "[mio-bridge] TCP connect FAIL %s:%d err=%d\n", ca->host, ca->port, err_code);
        enqueue_task(ctx, 1, 0, err_code ? err_code : 1, NULL, now_ms());
    }

    free(ca->host);
    free(ca->proxy_ip);
    free(ca);
    return NULL;
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_connect(JNIEnv *env, jobject self, jstring host, jint port, jstring proxyIp, jint proxyPort, jint timeoutMs, jint flag) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx || ctx->stop_worker || !host) return JNI_FALSE;
    ConnReqArgs *ca = (ConnReqArgs *)calloc(1, sizeof(ConnReqArgs));
    ca->ctx = ctx;
    {
        const char *utf = (*env)->GetStringUTFChars(env, host, NULL);
        ca->host = strdup(utf ? utf : "");
        if (utf) (*env)->ReleaseStringUTFChars(env, host, utf);
    }
    ca->port = port;
    ca->timeout_ms = timeoutMs;
    ca->proxy_port = proxyPort;
    if (proxyIp) {
        const char *pu = (*env)->GetStringUTFChars(env, proxyIp, NULL);
        ca->proxy_ip = strdup(pu ? pu : "");
        if (pu) (*env)->ReleaseStringUTFChars(env, proxyIp, pu);
    }
    fprintf(stderr, "[mio-bridge] native connect requested host=%s port=%d proxy=%s:%d timeout=%d flag=%d\n",
        ca->host, (int)port, ca->proxy_ip ? ca->proxy_ip : "(null)", (int)proxyPort, (int)timeoutMs, (int)flag);
    /* MNS native TCP connections use direct TCP; proxyIP on modern ServerProfile is normally empty. */
    if (ca->proxy_ip && !ca->proxy_ip[0]) { free(ca->proxy_ip); ca->proxy_ip = NULL; }

    if (mi_spawn_detached(connect_worker, ca)) return JNI_TRUE;
    free(ca->host); free(ca->proxy_ip); free(ca);
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_disconnect(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return JNI_FALSE;
    stop_ctx(ctx, 1);
    ctx->loop_running = 1; /* Java layer may reconnect via postMessage(1) without calling start() again */
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_sendData(JNIEnv *env, jobject self, jbyteArray data, jint seqNo, jint timeOutMs) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx || !data) return JNI_FALSE;
    mi_mutex_lock(&ctx->fd_lock);
    sock_t fd = ctx->fd;
    mi_mutex_unlock(&ctx->fd_lock);
    if (fd == SOCK_INV) {
        fprintf(stderr, "[mio-bridge] sendData on closed fd seq=%d\n", (int)seqNo);
        return JNI_FALSE;
    }
    jsize len = (*env)->GetArrayLength(env, data);
    jbyte *bytes = (*env)->GetByteArrayElements(env, data, NULL);
    if (!bytes) return JNI_FALSE;
    size_t off = 0;
    int ok = 1;
    mi_mutex_lock(&ctx->send_lock);
    while (off < (size_t)len) {
        int w = (int)send(fd, (const char *)(bytes + off), (int)(len - off), SEND_FLAGS);
        if (w > 0) { off += (size_t)w; continue; }
        if (w < 0 && sock_err_is_intr(SOCK_ERR_LAST)) continue;
        ok = 0;
        break;
    }
    mi_mutex_unlock(&ctx->send_lock);
    (*env)->ReleaseByteArrayElements(env, data, bytes, JNI_ABORT);
    if (ok) {
        enqueue_task(ctx, 7, seqNo, 0, NULL, now_ms());
    } else {
        if (close_socket_once(ctx, fd, NULL)) {
            enqueue_task(ctx, 2, 0, 0, NULL, now_ms());
        }
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_removeSendData(JNIEnv *env, jobject self, jint seqNo) {}
JNIEXPORT void JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_removeAllSendData(JNIEnv *env, jobject self) {}
JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_isSendDone(JNIEnv *env, jobject self, jint seqNo) { return JNI_TRUE; }
JNIEXPORT jboolean JNICALL Java_com_mi_milink_sdk_connection_ConnectionImpl_isRunning(JNIEnv *env, jobject self) {
    ConnCtx *ctx = ctx_from_self(env, self);
    if (!ctx) return JNI_FALSE;
    return ctx->loop_running ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)reserved;
#ifdef _WIN32
    WSADATA wsa;
    if (WSAStartup(MAKEWORD(2, 2), &wsa) != 0) return JNI_ERR;
#endif
    g_jvm = vm;
    return JNI_VERSION_1_6;
}
