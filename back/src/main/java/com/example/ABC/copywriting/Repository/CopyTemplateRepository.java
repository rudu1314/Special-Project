package com.example.ABC.copywriting.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.CopyTemplate;

public interface CopyTemplateRepository extends JpaRepository<CopyTemplate,Long> {
	Optional<CopyTemplate>  
	findFirstByCategory_IdAndChannelAndEnabledTrueOrderByVersionDesc
	(Long Category_Id,String Channel);
	
	  List<CopyTemplate>
	    findByCategory_IdAndChannelIgnoreCaseAndEnabledTrue(
	            Long categoryId,
	            String channel);
}
