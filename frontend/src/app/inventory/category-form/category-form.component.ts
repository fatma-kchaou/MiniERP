import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CategoryService, Category } from '../../core/services/category.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-category-form',
  templateUrl: './category-form.component.html',
  styleUrls: ['./category-form.component.css'],
  standalone: false,
})
export class CategoryFormComponent implements OnInit {
  category: Category = {
    name: '',
    description: '',
  };
  isEditMode: boolean = false;
  categoryId?: number;
  loading: boolean = false;
  submitting: boolean = false;

  constructor(
    private categoryService: CategoryService,
    private route: ActivatedRoute,
    private router: Router,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.params.subscribe((params) => {
      if (params['id']) {
        this.isEditMode = true;
        this.categoryId = +params['id'];
        this.loadCategory();
      }
    });
  }

  loadCategory(): void {
    this.loading = true;
    this.categoryService.getCategoryById(this.categoryId!).subscribe({
      next: (category) => {
        this.category = category;
        this.loading = false;
      },
      error: (error) => {
        console.error('Error loading category:', error);
        this.toastService.error('Failed to load category');
        this.loading = false;
        this.router.navigate(['/inventory/categories']);
      },
    });
  }

  onSubmit(): void {
    if (!this.category.name || !this.category.name.trim()) {
      this.toastService.error('Category name is required');
      return;
    }

    this.submitting = true;
    const operation = this.isEditMode
      ? this.categoryService.updateCategory(this.categoryId!, this.category)
      : this.categoryService.createCategory(this.category);

    operation.subscribe({
      next: () => {
        this.toastService.success(
          this.isEditMode ? 'Category updated successfully' : 'Category created successfully'
        );
        this.router.navigate(['/inventory/categories']);
      },
      error: (error) => {
        console.error('Error saving category:', error);
        this.toastService.error(error.error?.message || 'Failed to save category');
        this.submitting = false;
      },
    });
  }

  cancel(): void {
    this.router.navigate(['/inventory/categories']);
  }
}
