package org.crebs.coreui.pack.unicode;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import net.outmoded.packer.JsonTemplate;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Locale;

public abstract class AbstractUnicodeProvider implements UnicodeProviderInterface, JsonTemplate {

    @JsonIgnore
    @Override
    public abstract String getStringType();

    @JsonIgnore
    @Override
    public abstract @NotNull String getFilePath();

    @JsonProperty("type")
    public final String type;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("filter")
    private HashMap<String, Object> filter = null;

    @JsonIgnore
    public AbstractUnicodeProvider(UnicodeType type){
        this.type = String.valueOf(type).toLowerCase(Locale.ROOT);
    }

    public enum FilterType{
        UNICODE,
        JP
    }

    public void addCase(FilterType filterType, boolean value){
        if (filter == null)
            filter = new HashMap<>();

        filter.put((filterType == FilterType.UNICODE) ? "uniform" : "jp", value);
    }


}
