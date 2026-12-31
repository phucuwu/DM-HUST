package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;

/** The {@code application_review.evidence_refs} column as JSON. */
final class EvidenceRefsJson {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private EvidenceRefsJson() {}

  static String write(List<EvidenceRef> refs) {
    var array = JSON.createArrayNode();
    for (EvidenceRef ref : refs) {
      array.addObject().put("fileId", ref.fileId().toString()).put("version", ref.version());
    }
    return JSON.writeValueAsString(array);
  }

  static List<EvidenceRef> read(String json) {
    List<EvidenceRef> refs = new ArrayList<>();
    if (json != null) {
      for (JsonNode node : JSON.readTree(json)) {
        refs.add(
            new EvidenceRef(
                UUID.fromString(node.get("fileId").asString()), node.get("version").asInt()));
      }
    }
    return refs;
  }
}
