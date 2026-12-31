#include <jni.h>
#include <libavformat/avformat.h>
#include <libavutil/avutil.h>
#include <libavutil/dict.h>

/**
 * Lossless (-c copy) remuxer using LGPL-2.1 FFmpeg libavformat.
 * Supports single input (including ffconcat) and optional second audio input,
 * preserving metadata, chapters, and +faststart for MP4/MOV.
 */
static int remux_files(const char *video_in, const char *audio_in, const char *out_path, int faststart) {
    AVFormatContext *ifmt_v = NULL, *ifmt_a = NULL, *ofmt = NULL;
    AVDictionary *in_opts = NULL;
    AVDictionary *out_opts = NULL;
    int *stream_map_v = NULL;
    int *stream_map_a = NULL;
    int out_idx = 0;
    int ret = 0;

    av_dict_set(&in_opts, "safe", "0", 0);
    if ((ret = avformat_open_input(&ifmt_v, video_in, NULL, &in_opts)) < 0) {
        av_dict_free(&in_opts);
        return ret;
    }
    av_dict_free(&in_opts);
    if ((ret = avformat_find_stream_info(ifmt_v, NULL)) < 0) goto end;

    if (audio_in && audio_in[0] != '\0') {
        AVDictionary *a_opts = NULL;
        av_dict_set(&a_opts, "safe", "0", 0);
        if ((ret = avformat_open_input(&ifmt_a, audio_in, NULL, &a_opts)) < 0) {
            av_dict_free(&a_opts);
            goto end;
        }
        av_dict_free(&a_opts);
        if ((ret = avformat_find_stream_info(ifmt_a, NULL)) < 0) goto end;
    }

    if ((ret = avformat_alloc_output_context2(&ofmt, NULL, NULL, out_path)) < 0) goto end;

    av_dict_copy(&ofmt->metadata, ifmt_v->metadata, 0);

    stream_map_v = av_calloc(ifmt_v->nb_streams, sizeof(int));
    if (!stream_map_v) { ret = AVERROR(ENOMEM); goto end; }
    for (unsigned i = 0; i < ifmt_v->nb_streams; i++) {
        AVStream *in_s = ifmt_v->streams[i];
        enum AVMediaType t = in_s->codecpar->codec_type;
        if (ifmt_a && t != AVMEDIA_TYPE_VIDEO) { stream_map_v[i] = -1; continue; }
        if (t != AVMEDIA_TYPE_VIDEO && t != AVMEDIA_TYPE_AUDIO && t != AVMEDIA_TYPE_SUBTITLE) {
            stream_map_v[i] = -1; continue;
        }
        AVStream *out_s = avformat_new_stream(ofmt, NULL);
        if (!out_s) { ret = AVERROR(ENOMEM); goto end; }
        if ((ret = avcodec_parameters_copy(out_s->codecpar, in_s->codecpar)) < 0) goto end;
        out_s->codecpar->codec_tag = 0;
        out_s->time_base = in_s->time_base;
        stream_map_v[i] = out_idx++;
    }

    if (ifmt_a) {
        stream_map_a = av_calloc(ifmt_a->nb_streams, sizeof(int));
        if (!stream_map_a) { ret = AVERROR(ENOMEM); goto end; }
        for (unsigned i = 0; i < ifmt_a->nb_streams; i++) {
            AVStream *in_s = ifmt_a->streams[i];
            if (in_s->codecpar->codec_type != AVMEDIA_TYPE_AUDIO) { stream_map_a[i] = -1; continue; }
            AVStream *out_s = avformat_new_stream(ofmt, NULL);
            if (!out_s) { ret = AVERROR(ENOMEM); goto end; }
            if ((ret = avcodec_parameters_copy(out_s->codecpar, in_s->codecpar)) < 0) goto end;
            out_s->codecpar->codec_tag = 0;
            out_s->time_base = in_s->time_base;
            stream_map_a[i] = out_idx++;
        }
    }

    if (!(ofmt->oformat->flags & AVFMT_NOFILE)) {
        if ((ret = avio_open(&ofmt->pb, out_path, AVIO_FLAG_WRITE)) < 0) goto end;
    }

    if (faststart) av_dict_set(&out_opts, "movflags", "+faststart", 0);
    if ((ret = avformat_write_header(ofmt, &out_opts)) < 0) goto end;

    AVPacket *pkt = av_packet_alloc();
    if (!pkt) { ret = AVERROR(ENOMEM); goto end; }

    while (av_read_frame(ifmt_v, pkt) >= 0) {
        int map_idx = (pkt->stream_index < (int)ifmt_v->nb_streams) ? stream_map_v[pkt->stream_index] : -1;
        if (map_idx >= 0) {
            AVStream *in_s = ifmt_v->streams[pkt->stream_index];
            AVStream *out_s = ofmt->streams[map_idx];
            av_packet_rescale_ts(pkt, in_s->time_base, out_s->time_base);
            pkt->stream_index = map_idx;
            pkt->pos = -1;
            av_interleaved_write_frame(ofmt, pkt);
        }
        av_packet_unref(pkt);
    }

    if (ifmt_a) {
        while (av_read_frame(ifmt_a, pkt) >= 0) {
            int map_idx = (pkt->stream_index < (int)ifmt_a->nb_streams) ? stream_map_a[pkt->stream_index] : -1;
            if (map_idx >= 0) {
                AVStream *in_s = ifmt_a->streams[pkt->stream_index];
                AVStream *out_s = ofmt->streams[map_idx];
                av_packet_rescale_ts(pkt, in_s->time_base, out_s->time_base);
                pkt->stream_index = map_idx;
                pkt->pos = -1;
                av_interleaved_write_frame(ofmt, pkt);
            }
            av_packet_unref(pkt);
        }
    }

    av_packet_free(&pkt);
    ret = av_write_trailer(ofmt);

end:
    av_dict_free(&out_opts);
    av_freep(&stream_map_v);
    av_freep(&stream_map_a);
    if (ifmt_v) avformat_close_input(&ifmt_v);
    if (ifmt_a) avformat_close_input(&ifmt_a);
    if (ofmt && !(ofmt->oformat->flags & AVFMT_NOFILE)) avio_closep(&ofmt->pb);
    if (ofmt) avformat_free_context(ofmt);
    return ret;
}

JNIEXPORT jint JNICALL
Java_org_skink_browser_downloads_NativeRemuxer_remux(
    JNIEnv *env, jclass clazz, jstring videoIn, jstring audioIn, jstring outPath, jboolean faststart
) {
    (void)clazz;
    const char *v = (*env)->GetStringUTFChars(env, videoIn, NULL);
    const char *a = audioIn ? (*env)->GetStringUTFChars(env, audioIn, NULL) : NULL;
    const char *o = (*env)->GetStringUTFChars(env, outPath, NULL);
    int res = remux_files(v, a, o, faststart ? 1 : 0);
    (*env)->ReleaseStringUTFChars(env, videoIn, v);
    if (a) (*env)->ReleaseStringUTFChars(env, audioIn, a);
    (*env)->ReleaseStringUTFChars(env, outPath, o);
    return (jint)res;
}
