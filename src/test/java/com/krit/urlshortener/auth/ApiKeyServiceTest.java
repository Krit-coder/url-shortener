package com.krit.urlshortener.auth;

import com.krit.urlshortener.dto.ApiKeyResponse;
import com.krit.urlshortener.entity.ApiKey;
import com.krit.urlshortener.exception.InvalidApiKeyException;
import com.krit.urlshortener.repository.ApiKeyRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ApiKeyServiceTest {

    private final ApiKeyRepository repository = mock(ApiKeyRepository.class);
    private final ApiKeyService service = new ApiKeyService(repository);

    @Test
    void storesOnlyTheHash() {
        when(repository.save(any())).then(returnsFirstArg());

        ApiKeyResponse response = service.create("demo");

        ArgumentCaptor<ApiKey> saved = ArgumentCaptor.forClass(ApiKey.class);
        verify(repository).save(saved.capture());
        assertThat(response.apiKey()).matches("usk_[0-9a-zA-Z_-]{43}");
        assertThat(saved.getValue().getKeyHash())
                .hasSize(64)
                .isEqualTo(ApiKeyService.hash(response.apiKey()))
                .doesNotContain(response.apiKey());
    }

    @Test
    void malformedKeyNeverReachesTheDatabase() {
        assertThatThrownBy(() -> service.authenticate(null)).isInstanceOf(InvalidApiKeyException.class);
        assertThatThrownBy(() -> service.authenticate("wrong")).isInstanceOf(InvalidApiKeyException.class);
        verifyNoInteractions(repository);
    }
}
