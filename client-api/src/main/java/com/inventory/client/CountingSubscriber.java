package com.inventory.client;

import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/** Passes a response body through and reports how much of it has arrived. */
final class CountingSubscriber<T> implements BodySubscriber<T> {

    private final BodySubscriber<T> target;
    private final Progress progress;
    private final long total;
    private long received;

    CountingSubscriber(BodySubscriber<T> target, Progress progress, long total) {
        this.target = target;
        this.progress = progress;
        this.total = total;
    }

    @Override
    public CompletionStage<T> getBody() {
        return target.getBody();
    }

    @Override
    public void onSubscribe(Flow.Subscription subscription) {
        target.onSubscribe(subscription);
    }

    @Override
    public void onNext(List<ByteBuffer> parts) {
        received += parts.stream().mapToLong(ByteBuffer::remaining).sum();
        progress.update(received, total);
        target.onNext(parts);
    }

    @Override
    public void onError(Throwable error) {
        target.onError(error);
    }

    @Override
    public void onComplete() {
        target.onComplete();
    }
}
