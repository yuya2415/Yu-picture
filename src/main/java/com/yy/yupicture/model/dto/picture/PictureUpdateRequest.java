package com.yy.yupicture.model.dto.picture;

import lombok.Data;

import java.util.List;

@Data
public class PictureUpdateRequest {
  private Long id;
  private String name;
  private String introduction;
  private String category;
  private List<String> tags;

}
