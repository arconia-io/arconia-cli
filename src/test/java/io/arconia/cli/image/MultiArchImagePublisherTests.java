package io.arconia.cli.image;

import java.util.List;

import org.junit.jupiter.api.Test;

import land.oras.Registry;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MultiArchImagePublisher}.
 */
class MultiArchImagePublisherTests {

    @Test
    void whenRegistryIsNullThenThrow() {
        assertThatThrownBy(() -> new MultiArchImagePublisher(null, new TestConsole()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registry cannot be null");
    }

    @Test
    void whenConsoleIsNullThenThrow() {
        assertThatThrownBy(() -> new MultiArchImagePublisher(Registry.builder().build(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("console cannot be null");
    }

    @Test
    void publishWithNullBaseImageNameThrows() {
        var publisher = new MultiArchImagePublisher(Registry.builder().build(), new TestConsole());
        var platformImages = List.of(new MultiArchImagePublisher.PlatformImage("reg/app:1.0-amd64", "linux/amd64"));
        assertThatThrownBy(() -> publisher.publish(null, platformImages))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publishWithEmptyPlatformImagesThrows() {
        var publisher = new MultiArchImagePublisher(Registry.builder().build(), new TestConsole());
        assertThatThrownBy(() -> publisher.publish("reg/app:1.0", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void platformImageWithNullImageRefThrows() {
        assertThatThrownBy(() -> new MultiArchImagePublisher.PlatformImage(null, "linux/amd64"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void platformImageWithNullPlatformStringThrows() {
        assertThatThrownBy(() -> new MultiArchImagePublisher.PlatformImage("reg/app:1.0-amd64", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void platformImageWithEmptyImageRefThrows() {
        assertThatThrownBy(() -> new MultiArchImagePublisher.PlatformImage("", "linux/amd64"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void platformImageWithEmptyPlatformStringThrows() {
        assertThatThrownBy(() -> new MultiArchImagePublisher.PlatformImage("reg/app:1.0-amd64", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
